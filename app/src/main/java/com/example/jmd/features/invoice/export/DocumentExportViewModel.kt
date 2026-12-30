package com.example.jmd.features.invoice.export

import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.UiText
import com.example.jmd.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

enum class ExportAction { PRINT, DOWNLOAD, SHARE, DOWNLOAD_ALL }

sealed interface DownloadAllState {
    data object Preparing : DownloadAllState
    data class Generating(val type: DocumentType) : DownloadAllState

    /** Stays until the user retries or closes it. */
    data class Failed(val failed: List<DocumentType>, val savedNames: List<String>) : DownloadAllState
}

sealed interface ExportEvent {
    data class Message(val text: UiText) : ExportEvent
    data class Share(val pdf: File) : ExportEvent
}

/** Lives in a ViewModel so that rotating the phone does not stop an export. */
class DocumentExportViewModel @JvmOverloads constructor(
    application: Application,
    private val exporter: DocumentPdfExporter = DocumentPdfExporter(application),
    private val downloads: DownloadsFolder = DownloadsFolder(application)
) : AndroidViewModel(application) {

    /** What is in progress. Nothing else can be started until it is null again. */
    private val _running = MutableStateFlow<ExportAction?>(null)
    val running = _running.asStateFlow()

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _downloadAll = MutableStateFlow<DownloadAllState?>(null)
    val downloadAll = _downloadAll.asStateFlow()

    /** What Download All has done so far, so that a retry only does the rest. */
    private class Batch(val load: suspend () -> List<ExportDocument>) {
        val pdfs = mutableMapOf<DocumentType, File>()
        val savedNames = mutableMapOf<DocumentType, String>()
    }

    private var batch: Batch? = null

    fun download(document: ExportDocument) = export(ExportAction.DOWNLOAD, R.string.error_pdf_download) {
        val pdf = exporter.createPdf(document)
        try {
            ExportEvent.Message(UiText(R.string.pdf_downloaded, downloads.save(pdf)))
        } finally {
            exporter.delete(pdf)
        }
    }

    fun share(document: ExportDocument) = export(ExportAction.SHARE, R.string.error_pdf_share) {
        ExportEvent.Share(exporter.createPdf(document))
    }

    /**
     * Saves the tax invoice, challan and guarantee of one invoice as three PDFs.
     * A document that is missing from [load], or has no HTML, counts as failed.
     */
    fun downloadAll(load: suspend () -> List<ExportDocument>) = runBatch { Batch(load) }

    fun retryDownloadAll() = runBatch { batch }

    fun closeDownloadAll() {
        if (_running.value == ExportAction.DOWNLOAD_ALL) return
        batch?.pdfs?.values?.forEach(exporter::delete)
        batch = null
        _downloadAll.value = null
    }

    private fun runBatch(getBatch: () -> Batch?) {
        if (!_running.compareAndSet(null, ExportAction.DOWNLOAD_ALL)) return
        val current = getBatch()
        batch = current

        viewModelScope.launch {
            try {
                if (current != null) saveDocuments(current)
            } finally {
                _running.value = null
            }
        }
    }

    private suspend fun saveDocuments(batch: Batch) {
        _downloadAll.value = DownloadAllState.Preparing
        val documents = attempt("Loading documents") { batch.load() }.orEmpty().associateBy { it.type }

        val remaining = DocumentType.entries - batch.savedNames.keys
        remaining.forEach { type ->
            _downloadAll.value = DownloadAllState.Generating(type)
            attempt("DOWNLOAD_ALL $type") {
                val document = documents[type]?.takeIf { it.html.isNotBlank() } ?: error("No document")
                val pdf = batch.pdfs[type]?.takeIf { it.exists() }
                    ?: exporter.createPdf(document).also { batch.pdfs[type] = it }

                batch.savedNames[type] = downloads.save(pdf)
                batch.pdfs.remove(type)
                exporter.delete(pdf)
            }
        }

        val failed = DocumentType.entries - batch.savedNames.keys
        if (failed.isEmpty()) {
            this.batch = null
            _downloadAll.value = null
            showMessage(R.string.download_all_done)
        } else {
            _downloadAll.value = DownloadAllState.Failed(failed, batch.savedNames.values.toList())
        }
    }

    /** [print] opens the print dialog and then reports whether that worked. */
    fun print(print: (onReady: (Boolean) -> Unit) -> Unit) {
        if (!_running.compareAndSet(null, ExportAction.PRINT)) return

        val onReady = { opened: Boolean ->
            _running.value = null
            if (!opened) showMessage(R.string.error_print)
        }
        try {
            print(onReady)
        } catch (e: Exception) {
            Log.e(TAG, "PRINT failed", e)
            onReady(false)
        }
    }

    fun showMessage(@StringRes id: Int) {
        _events.trySend(ExportEvent.Message(UiText(id)))
    }

    private fun export(action: ExportAction, @StringRes error: Int, block: suspend () -> ExportEvent) {
        if (!_running.compareAndSet(null, action)) return

        viewModelScope.launch {
            try {
                _events.send(attempt(action.name, block) ?: ExportEvent.Message(UiText(error)))
            } finally {
                _running.value = null
            }
        }
    }

    /** Null if [block] failed. */
    private suspend fun <T : Any> attempt(name: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: Exception) {
        // A timeout is an error for the user; other cancellations are not
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
        Log.e(TAG, "$name failed", e)
        null
    }

    private companion object {
        const val TAG = "DocumentExport"
    }
}
