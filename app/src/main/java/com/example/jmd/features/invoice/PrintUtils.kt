package com.example.jmd.features.invoice


import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.jmd.features.invoice.export.ExportDocument

/**
 * Page setup of print and PDF alike. The margins come from the templates' own
 * "@page" rule, so none are added here.
 */
val A4_PRINT_ATTRIBUTES: PrintAttributes
    get() = PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .setResolution(PrintAttributes.Resolution("pdf", "PDF", 300, 300))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .build()

/**
 * Loads [html] off screen, for print and PDF alike. [onResult] is called once, after
 * images and fonts are loaded too; with false if the page could not be shown.
 */
fun loadForPrint(context: Context, html: String, onResult: (loaded: Boolean) -> Unit): WebView {

    val webView = WebView(context)

    webView.settings.javaScriptEnabled = true

    // The phone's font size setting must not change the size of a printed document
    webView.settings.textZoom = 100

    webView.webViewClient = object : WebViewClient() {

        private var isDone = false

        override fun onPageFinished(view: WebView?, url: String?) = finish(true)

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            finish(false)
            return true
        }

        private fun finish(loaded: Boolean) {
            if (isDone) return
            isDone = true
            onResult(loaded)
        }
    }

    webView.loadDataWithBaseURL(
        null,
        html,
        "text/html",
        "UTF-8",
        null
    )

    return webView
}

/** [context] must be an activity. [onReady] is called when the print dialog has been opened, or has failed to. */
fun printInvoice(context: Context, document: ExportDocument, onReady: (opened: Boolean) -> Unit) {

    var webView: WebView? = null

    webView = loadForPrint(context, document.html) { loaded ->

        val opened = loaded && runCatching {

            val printManager =
                context.getSystemService(Context.PRINT_SERVICE) as PrintManager

            // The dialog suggests this name when saving as PDF
            printManager.print(
                document.name,
                webView!!.createPrintDocumentAdapter(document.name),
                A4_PRINT_ATTRIBUTES
            )
        }.isSuccess

        onReady(opened)
    }
}
