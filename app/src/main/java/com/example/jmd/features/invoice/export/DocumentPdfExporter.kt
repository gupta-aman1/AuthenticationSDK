package com.example.jmd.features.invoice.export

import android.content.Context
import android.os.ParcelFileDescriptor
import android.print.writePdf
import android.webkit.WebView
import com.example.jmd.features.invoice.A4_PRINT_ATTRIBUTES
import com.example.jmd.features.invoice.loadForPrint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Makes the PDF of any document from its HTML, with the WebView's own print engine.
 * That is what the print dialog uses too, so the PDF is what would be printed.
 */
class DocumentPdfExporter(private val context: Context) {

    private val folder get() = File(context.cacheDir, FOLDER)

    /** The PDF, alone in a folder of its own so that it can carry its proper name. */
    suspend fun createPdf(document: ExportDocument): File {
        val pdf = withContext(Dispatchers.IO) {
            deleteOldFiles()
            val target = File(folder, UUID.randomUUID().toString())
            if (!target.mkdirs()) throw IOException("Cannot create $target")
            File(target, document.fileName)
        }

        var isComplete = false
        try {
            // WebView only works on the main thread; it makes the pages without blocking it.
            withTimeout(TIMEOUT_MS) {
                withContext(Dispatchers.Main) { write(document, pdf) }
            }
            isComplete = true
        } finally {
            if (!isComplete) delete(pdf)
        }
        return pdf
    }

    fun delete(pdf: File) {
        pdf.parentFile?.deleteRecursively()
    }

    private suspend fun write(document: ExportDocument, pdf: File) {
        var webView: WebView? = null
        try {
            val loaded = suspendCancellableCoroutine { continuation ->
                webView = loadForPrint(context, document.html) { continuation.resume(it) }
            }
            if (!loaded) throw IOException("The document could not be loaded")

            ParcelFileDescriptor.open(
                pdf,
                ParcelFileDescriptor.MODE_READ_WRITE or
                        ParcelFileDescriptor.MODE_CREATE or
                        ParcelFileDescriptor.MODE_TRUNCATE
            ).use {
                webView!!.createPrintDocumentAdapter(document.name).writePdf(A4_PRINT_ATTRIBUTES, it)
            }
            if (pdf.length() == 0L) throw IOException("The PDF is empty")
        } finally {
            webView?.destroy()
        }
    }

    /**
     * Android does not tell when the receiving app has finished reading a shared
     * file, so shared files are kept for a day.
     */
    private fun deleteOldFiles() {
        val limit = System.currentTimeMillis() - KEEP_MS
        folder.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
    }

    private companion object {
        /** Also in res/xml/shared_file_paths.xml */
        const val FOLDER = "shared_documents"
        const val TIMEOUT_MS = 60_000L
        const val KEEP_MS = 24 * 60 * 60 * 1000L
    }
}
