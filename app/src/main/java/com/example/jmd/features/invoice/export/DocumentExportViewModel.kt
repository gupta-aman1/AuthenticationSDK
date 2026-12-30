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

enum class ExportAction { PRINT, DOWNLOAD, SHARE }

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
                _events.send(block())
            } catch (e: Exception) {
                // A timeout is an error for the user; other cancellations are not
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                Log.e(TAG, "$action failed", e)
                showMessage(error)
            } finally {
                _running.value = null
            }
        }
    }

    private companion object {
        const val TAG = "DocumentExport"
    }
}
