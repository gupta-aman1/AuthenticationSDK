package com.example.jmd.features.invoice


import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient

fun printInvoice(context: Context, html: String) {

    val webView = WebView(context)

    webView.settings.javaScriptEnabled = true

    webView.loadDataWithBaseURL(
        null,
        html,
        "text/html",
        "UTF-8",
        null
    )

    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {

            val printManager =
                context.getSystemService(Context.PRINT_SERVICE) as PrintManager

            val adapter =
                webView.createPrintDocumentAdapter("Invoice")

            printManager.print(
                "Invoice_Print",
                adapter,
                PrintAttributes.Builder().build()
            )
        }
    }
}