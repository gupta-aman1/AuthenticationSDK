package com.example.jmd.features.poscan.presentation

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.UiText
import com.example.core.localization.label
import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.imaging.ImportException
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.location.PinCodeStateFinder
import com.example.jmd.features.poscan.location.StateLookup
import com.example.jmd.features.poscan.ocr.PageFiles
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.PoReader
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
    /** Reading the pages again to confirm the values. */
    val isChecking: Boolean = false,
    val review: PoReview? = null
) {
    val canProcess get() = pages.isNotEmpty() && pages.none { it.isPreparing } && !isImporting
}

@HiltViewModel
class PoScanViewModel @Inject constructor(
    private val files: ScanFileStore,
    private val images: PageImageProcessor,
    private val reader: PoReader,
    private val invoices: InvoiceRepository,
    private val stateFinder: PinCodeStateFinder,
    stateRepository: StateRepository
) : ViewModel() {

    val states: List<StateModel> = stateRepository.getStates()

    private val _state = MutableStateFlow(PoScanState())
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Full-size images are large, so only one is ever handled at a time. */
    private val imageLock = Mutex()

    private var processing: Job? = null
    private var stateSearch: Job? = null
    private var nextId = 0

    // ── Pages ───────────────────────────────────────────────────

    fun newCaptureFile(): File = files.newFile(".jpg")

    fun onCaptured(file: File) {
        if (state.value.pages.size >= MAX_PAGES) {
            file.delete()
            showMessage(UiText(R.string.scan_error_max_pages, MAX_PAGES))
            return
        }
        addPage(file)
        show(ScanStage.PAGES)
    }

    fun onCaptureFailed() = showMessage(UiText(R.string.scan_error_photo))

    fun onFilesChosen(uris: List<Uri>) {

        if (uris.isEmpty() || state.value.isImporting) return

        _state.update { it.copy(isImporting = true) }

        viewModelScope.launch {
            try {
                for (uri in uris) {
                    val room = MAX_PAGES - state.value.pages.size
                    if (room <= 0) throw ImportException(UiText(R.string.scan_error_max_pages, MAX_PAGES))
                    withContext(Dispatchers.IO) { imageLock.withLock { files.import(uri, room) } }.forEach(::addPage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImportException) {
                showMessage(e.text)
            } catch (e: Exception) {
                logFailure("Import", e)
                showMessage(UiText(R.string.scan_error_file))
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
                issues.firstOrNull()?.let { showMessage(UiText(it.message)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure("Page clean-up", e)
                removePage(id)
                showMessage(UiText(R.string.scan_error_image_damaged))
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
                showMessage(UiText(R.string.scan_error_rotate))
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

        stateSearch?.cancel()

        val pages = state.value.pages
        _state.update { it.copy(stage = ScanStage.PROCESSING, processingPage = 1, isChecking = false) }

        processing = viewModelScope.launch {
            try {
                val reading = withContext(Dispatchers.Default) {
                    imageLock.withLock {
                        reader.read(pages.map { PageFiles(it.original, it.processed) }) { page, isChecking ->
                            _state.update { it.copy(processingPage = page, isChecking = isChecking) }
                        }
                    }
                }

                if (reading.pages.all { it.words.isEmpty() }) {
                    showMessage(UiText(R.string.scan_error_no_text))
                    show(ScanStage.PAGES)
                    return@launch
                }

                val unreadable = reading.pages.filterNot(PageReader::isReadable)
                unreadable.forEach { page ->
                    updatePage(pages[page.number - 1].id) {
                        it.copy(issues = (it.issues + ScanIssue.UNREADABLE).distinct())
                    }
                }

                val found = PoReviewMapper.toReview(reading.document, states)
                val review = lookUp(
                    reading.document,
                    found.copy(
                        warnings = unreadable.map {
                            UiText(R.string.review_warn_page_unreadable, it.number)
                        } + found.warnings
                    )
                )
                _state.update { it.copy(stage = ScanStage.REVIEW, review = review) }
                findBuyerState()

            } catch (e: TimeoutCancellationException) {
                showMessage(UiText(R.string.scan_error_timeout))
                show(ScanStage.PAGES)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure("OCR", e)
                showMessage(UiText(R.string.scan_error_reading))
                show(ScanStage.PAGES)
            }
        }
    }

    fun cancelProcessing() {
        processing?.cancel()
        show(ScanStage.PAGES)
    }

    private suspend fun lookUp(document: PoDocument, review: PoReview): PoReview {

        val matches = document.buyer.gstin?.let { invoices.searchCustomersByGstin(it.value) }.orEmpty()
            .ifEmpty {
                customersNamed(
                    review.buyer.name.value, document.fields[PoField.ORGANISATION]?.value.orEmpty()
                )
            }

        return review.copy(customerMatches = matches, existingInvoices = existingInvoices(review.poNumber.value))
    }

    /**
     * Every railway has an "AMM", so a designation only matches a customer at the
     * same organisation. Customers saved under the organisation's own name also match.
     */
    private suspend fun customersNamed(designation: String, organisation: String): List<CustomerSuggestion> {

        if (organisation.isBlank()) return emptyList()

        val officers = if (designation.isBlank()) emptyList() else invoices.searchCustomersByName(designation)
            .filter { it.address.contains(organisation, ignoreCase = true) }

        return officers + invoices.searchCustomersByName(organisation)
    }

    private suspend fun existingInvoices(poNumber: String) =
        if (poNumber.isBlank()) emptyList() else invoices.getInvoiceNumbersByPo(poNumber)

    /** Selects the state of the buyer's PIN code. A state from any other source is never replaced. */
    private fun findBuyerState() {

        stateSearch?.cancel()

        val buyer = state.value.review?.buyer ?: return
        if (buyer.state != null && !buyer.isStateFromPin) return

        val pin = buyer.pin.value
        // A doubtful PIN code could lead to the wrong state, and so to the wrong tax.
        val canSearch = PinCodeStateFinder.isPinCode(pin) && !buyer.pin.needsReview

        // The state of an earlier PIN code no longer applies.
        updateBuyer {
            it.copy(
                state = null,
                isStateFromPin = false,
                stateNote = when {
                    canSearch -> UiText(R.string.review_state_searching, pin)
                    pin.isBlank() -> null
                    else -> UiText(R.string.review_state_pin_unclear)
                }
            )
        }
        if (!canSearch) return

        stateSearch = viewModelScope.launch {
            val result = stateFinder.find(pin)
            updateBuyer { if (it.state != null || it.pin.value != pin) it else it.withResult(pin, result) }
        }
    }

    private fun ReviewParty.withResult(pin: String, result: StateLookup): ReviewParty = when (result) {
        is StateLookup.Found -> {
            // The address is "ORGANISATION, CITY".
            val city = address.value.substringAfterLast(',', "").trim()
            if (city.isEmpty() || result.covers(city)) {
                copy(state = result.state, isStateFromPin = true, stateNote = UiText(R.string.review_state_from_pin, pin))
            } else {
                copy(
                    stateNote = UiText(
                        R.string.review_state_other_city,
                        pin, result.district, result.state.label ?: result.state.stateName, city
                    )
                )
            }
        }

        is StateLookup.Conflicting ->
            copy(stateNote = UiText(R.string.review_state_conflict, pin, result.stateNames.joinToString()))

        StateLookup.NotFound -> copy(stateNote = UiText(R.string.review_state_not_found, pin))
        StateLookup.Unavailable -> copy(stateNote = UiText(R.string.review_state_unavailable))
    }

    private fun updateBuyer(change: (ReviewParty) -> ReviewParty) =
        updateReview { it.copy(buyer = change(it.buyer)) }

    // ── Review ──────────────────────────────────────────────────

    fun updateReview(change: (PoReview) -> PoReview) {
        val pin = state.value.review?.buyer?.pin?.value
        _state.update { current -> current.copy(review = current.review?.edited(change)) }
        if (state.value.review?.buyer?.pin?.value != pin) findBuyerState()
    }

    fun setBuyerLink(link: BuyerLink, isLinked: Boolean) {
        updateReview { it.setBuyerLink(link, isLinked) }
        // The lookup's answer is ignored while another state is set, so ask again.
        if (link == BuyerLink.STATE && !isLinked && state.value.review?.buyer?.state == null) findBuyerState()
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
    fun useCustomer(customer: CustomerSuggestion) {
        // The saved customer can be in another state.
        stateSearch?.cancel()
        updateReview { it.withBuyer(customer) }
    }

    private fun PoReview.withBuyer(customer: CustomerSuggestion) = copy(
        buyer = ReviewParty(
            name = buyer.name.edit(customer.name),
            phone = buyer.phone.edit(customer.phone),
            address = buyer.address.edit(customer.address),
            gstin = buyer.gstin.edit(customer.gstin),
            state = states.firstOrNull { it.stateCode == customer.stateId }
        ),
        buyerLinks = emptyMap(),
        customerMatches = emptyList()
    )

    /**
     * Re-checks for duplicates, since the PO number may have been corrected on the review screen.
     * Missing details are checked by the invoice form, the same way as for a manual bill.
     */
    fun confirm(onDuplicate: () -> Unit, onReady: (PoReview) -> Unit) {

        val review = state.value.review ?: return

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

    private fun showMessage(message: UiText) {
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
