package com.example.jmd.features.invoice.presentation.create_bill

import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.jmd.R
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.view_bill.ViewBillListViewModel
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.features.invoice.printInvoice

@Composable
fun InvoiceHtmlPreviewScreen(
    //viewModel: InvoiceViewModel?=null,
    viewModel: ViewBillListViewModel,
    invoiceId: String?,
    type: String?,
    state: InvoiceFormState?=null,
 //   onLoadInvoiceFromDB: () -> Unit,
   // onGenerateHtml: () -> String?
) {

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var html by remember { mutableStateOf<String?>(null) }


    val invoice by viewModel.invoiceData.collectAsState()


    //load data
    LaunchedEffect(invoiceId) {

        invoiceId?.let {
            // onLoadInvoiceFromDB()
            System.out.println("MY ID " + invoiceId)
            viewModel?.loadInvoiceByNumber(invoiceId)

            /// yaha pe ab ViewList ka view model jaega abhi wala null hai
        }
    }



    invoice?.let { data ->

        val html = remember(data) {

            viewModel.generateInvoiceHtml(
                invoice = data,
                context = context,
                type=type
            )
        }

        // ✅ GENERATE HTML
        LaunchedEffect(state) {


            //html = viewModel.generateHtml(context)

            //html = viewModel?.loadLatestInvoice(context)

            //Challan

            // html = viewModel?.loadLatestChallan(context)

            // Guarantee

            // html = viewModel?.loadLatestGuarantee(context)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(16.dp)
                .statusBarsPadding()
        ) {


            html?.let { htmlData ->

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth(),
                    factory = {
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            setInitialScale(100)
                        }
                    },
                    update = {
                        it.loadDataWithBaseURL(null, htmlData, "text/html", "UTF-8", null)
                    }
                )
            }


            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    html?.let {
                        printInvoice(context, it)
                    }
                }
            ) {
                Text(stringResource(R.string.invoice_print))
            }
        }
    }
}


