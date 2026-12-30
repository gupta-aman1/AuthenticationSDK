package com.example.jmd.features.poscan.presentation

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.extraction.PoExtractor
import com.example.jmd.features.poscan.imaging.ImportException
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.ocr.PageReader
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

enum class ScanStage { CAMERA, PAGES, PROCESSING, REVIEW }

data class ScanPage(
    val id: Int,
    val original: File,
    val processed: File,
    val isPreparing: Boolean = true,
    val isCropped: Boolean = true,
    val issues: List<ScanIssue> = emptyList(),
    /** Changes whenever the processed file is rewritten, so previews reload. */
    val version: Int = 0
)

data class PoScanState(
    val stage: ScanStage = ScanStage.CAMERA,
    val pages: List<ScanPage> = emptyList(),
    val isImporting: Boolean = false,
    val processingPage: Int = 0,
    val review: PoReview? = null
) {
    val canProcess get() = pages.isNotEmpty() && pages.none { it.isPreparing } && !isImporting
}

@HiltViewModel
class PoScanViewModel @Inject constructor(
    private val files: ScanFileStore,
    private val images: PageImageProcessor,
    private val reader: PageReader,
    private val extractor: PoExtractor,
    private val invoices: InvoiceRepository,
    stateRepository: StateRepository
) : ViewModel() {

    val states: List<StateModel> = stateRepository.getStates()

    private val _state = MutableStateFlow(PoScanState())
    val state = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Full-size images are large, so only one is ever handled at a time. */
    private val imageLock = Mutex()

    private var processing: Job? = null
    private var nextId = 0

    // ── Pages ───────────────────────────────────────────────────

    fun newCaptureFile(): File = files.newFile(".jpg")

    fun onCaptured(file: File) {
        if (state.value.pages.size >= MAX_PAGES) {
            file.delete()
            showMessage("Up to $MAX_PAGES pages can be scanned.")
            return
        }
        addPage(file)
        show(ScanStage.PAGES)
    }

    fun onCaptureFailed() = showMessage("The photo could not be taken. Please try again.")

    fun onFilesChosen(uris: List<Uri>) {

        if (uris.isEmpty() || state.value.isImporting) return

        _state.update { it.copy(isImporting = true) }

        viewModelScope.launch {
            try {
                for (uri in uris) {
                    val room = MAX_PAGES - state.value.pages.size
                    if (room <= 0) throw ImportException("Up to $MAX_PAGES pages can be scanned.")
                    withContext(Dispatchers.IO) { imageLock.withLock { files.import(uri, room) } }.forEach(::addPage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImportException) {
                showMessage(e.message!!)
            } catch (e: Exception) {
                logFailure("Import", e)
                showMessage("The file could not be read.")
            } finally {
                _state.update { it.copy(isImporting = false) }
            }

            if (state.value.pages.isNotEmpty()) show(ScanStage.PAGES)
        }
    }

    private fun addPage(original: File) {
        val page = ScanPage(nextId++, original, files.newFile("_clean.jpg"))
        _state.update { it.copy(pages = it.pages + page) }
        prepare(page.id)
    }

    private fun prepare(id: Int) {

        updatePage(id) { it.copy(isPreparing = true) }

        viewModelScope.launch {
            val page = state.value.pages.find { it.id == id } ?: return@launch
            try {
                val issues = withContext(Dispatchers.Default) {
                    imageLock.withLock { images.process(page.original, page.processed, page.isCropped) }
                }
                updatePage(id) { it.copy(isPreparing = false, issues = issues, version = it.version + 1) }
                issues.firstOrNull()?.let { showMessage(it.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure("Page clean-up", e)
                removePage(id)
                showMessage("This image is damaged and could not be read.")
            }
        }
    }

    fun toggleCrop(id: Int) {
        updatePage(id) { it.copy(isCropped = !it.isCropped) }
        prepare(id)
    }

    fun rotatePage(id: Int) {

        val page = state.value.pages.find { it.id == id && !it.isPreparing } ?: return
        updatePage(id) { it.copy(isPreparing = true) }

        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    imageLock.withLock { images.rotateFile(page.processed, 90f) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure("Rotate", e)
                showMessage("The page could not be rotated.")
            }
            updatePage(id) { it.copy(isPreparing = false, version = it.version + 1) }
        }
    }

    fun removePage(id: Int) {
        state.value.pages.find { it.id == id }?.let {
            it.original.delete()
            it.processed.delete()
        }
        _state.update { current -> current.copy(pages = current.pages.filterNot { it.id == id }) }
        if (state.value.pages.isEmpty()) show(ScanStage.CAMERA)
    }

    fun retakePage(id: Int) {
        removePage(id)
        show(ScanStage.CAMERA)
    }

    fun show(stage: ScanStage) = _state.update { it.copy(stage = stage) }

    // ── Reading the PO ──────────────────────────────────────────

    fun process() {

        // Ignores repeat taps while a run is active.
        if (processing?.isActive == true || !state.value.canProcess) return

        val pages = state.value.pages
        _state.update { it.copy(stage = ScanStage.PROCESSING, processingPage = 1) }

        processing = viewModelScope.launch {
            try {
                val results = pages.mapIndexed { index, page ->
                    _state.update { it.copy(processingPage = index + 1) }
                    withContext(Dispatchers.Default) {
                        imageLock.withLock { reader.read(page.original, page.processed, index + 1) }
                    }
                }

                if (results.all { it.words.isEmpty() }) {
                    showMessage("No text was found. Please retake the photo.")
                    show(ScanStage.PAGES)
                    return@launch
                }

                results.forEachIndexed { index, result ->
                    if (!PageReader.isReadable(result)) {
                        updatePage(pages[index].id) { it.copy(issues = (it.issues + ScanIssue.UNREADABLE).distinct()) }
                    }
                }

                val document = withContext(Dispatchers.Default) { extractor.extract(results) }
                val review = lookUp(document, PoReviewMapper.toReview(document, states))
                _state.update { it.copy(stage = ScanStage.REVIEW, review = review) }

            } catch (e: TimeoutCancellationException) {
                showMessage("Reading the PO took too long. Please try again.")
                show(ScanStage.PAGES)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure("OCR", e)
                showMessage("The PO could not be read. Please try again.")
                show(ScanStage.PAGES)
            }
        }
    }

    fun cancelProcessing() {
        processing?.cancel()
        show(ScanStage.PAGES)
    }

    private suspend fun lookUp(document: PoDocument, review: PoReview): PoReview {

        val gstin = document.buyer.gstin?.value
        val name = review.buyer.name.value

        val matches = gstin?.let { invoices.searchCustomersByGstin(it) }.orEmpty()
            .ifEmpty { if (name.isBlank()) emptyList() else invoices.searchCustomersByName(name) }

        return review.copy(customerMatches = matches, existingInvoices = existingInvoices(review.poNumber.value))
    }

    private suspend fun existingInvoices(poNumber: String) =
        if (poNumber.isBlank()) emptyList() else invoices.getInvoiceNumbersByPo(poNumber)

    // ── Review ──────────────────────────────────────────────────

    fun updateReview(change: (PoReview) -> PoReview) {
        _state.update { current -> current.copy(review = current.review?.let(change)) }
    }

    fun updateItem(id: Int, change: (ReviewItem) -> ReviewItem) = updateReview { review ->
        review.copy(items = review.items.map { if (it.id == id) change(it) else it })
    }

    fun addItem() = updateReview { review ->
        review.copy(items = review.items + ReviewItem(id = (review.items.maxOfOrNull { it.id } ?: -1) + 1))
    }

    fun removeItem(id: Int) = updateReview { review ->
        review.copy(items = review.items.filterNot { it.id == id })
    }

    /** Fills the buyer from an earlier invoice; saved customer records are not changed. */
    fun useCustomer(customer: CustomerSuggestion) = updateReview { review ->
        review.copy(
            buyer = ReviewParty(
                name = review.buyer.name.edit(customer.name),
                phone = review.buyer.phone.edit(customer.phone),
                address = review.buyer.address.edit(customer.address),
                gstin = review.buyer.gstin.edit(customer.gstin),
                state = states.firstOrNull { it.stateCode == customer.stateId }
            ),
            customerMatches = emptyList()
        )
    }

    /** Re-checks for duplicates, since the PO number may have been corrected on the review screen. */
    fun confirm(onDuplicate: () -> Unit, onReady: (PoReview) -> Unit) {

        val review = state.value.review ?: return
        review.blockingProblem?.let { return showMessage(it) }

        viewModelScope.launch {
            val existing = existingInvoices(review.poNumber.value)
            updateReview { it.copy(existingInvoices = existing) }
            if (existing.isEmpty()) onReady(review) else onDuplicate()
        }
    }

    // ── Helpers ─────────────────────────────────────────────────

    private fun updatePage(id: Int, change: (ScanPage) -> ScanPage) = _state.update { current ->
        current.copy(pages = current.pages.map { if (it.id == id) change(it) else it })
    }

    private fun showMessage(message: String) {
        _messages.trySend(message)
    }

    /** Only the error type is logged; messages could contain text from the PO. */
    private fun logFailure(step: String, error: Exception) {
        Log.e(TAG, "$step failed: ${error.javaClass.simpleName}")
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here, and deleting must not block the UI.
        CoroutineScope(Dispatchers.IO).launch { imageLock.withLock { files.clear() } }
    }

    private companion object {
        const val TAG = "PoScan"
        const val MAX_PAGES = 10
    }
}
