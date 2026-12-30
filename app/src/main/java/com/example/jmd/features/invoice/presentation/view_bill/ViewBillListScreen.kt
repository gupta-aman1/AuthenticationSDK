package com.example.jmd.features.invoice.presentation.view_bill

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jmd.R
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.presentation.create_bill.component.ExportEvents
import com.example.jmd.features.invoice.presentation.create_bill.component.rememberDownloadPermission
import com.example.jmd.features.invoice.presentation.view_bill.components.DownloadAllDialog
import com.example.jmd.features.invoice.presentation.view_bill.components.InvoiceCard


@Composable
fun ViewBillListScreen(
    viewModel: ViewBillListViewModel = hiltViewModel(),
    onOpenPdf: (String, String) -> Unit,
    onEditInvoice: (Int) -> Unit,
    showToast: (String) -> Unit,
    exportViewModel: DocumentExportViewModel = viewModel()
) {

    val appContext = LocalContext.current.applicationContext

    // Saved, because the permission dialog can outlive this screen
    var downloadNumber by rememberSaveable { mutableStateOf("") }

    val downloadAll = rememberDownloadPermission(exportViewModel) {
        val invoiceNumber = downloadNumber
        exportViewModel.downloadAll { viewModel.loadDocuments(invoiceNumber, appContext) }
    }

    ExportEvents(exportViewModel)
    DownloadAllDialog(exportViewModel)

    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {

        viewModel.action.collect { action ->

            when (action) {

                is ViewBillListAction.OpenBill -> {
                    onOpenPdf(action.invoiceNumber,"bill")
                }

                is ViewBillListAction.OpenChallan -> {
                    onOpenPdf(action.invoiceNumber,"challan")
                }

                is ViewBillListAction.OpenCertificate -> {
                    onOpenPdf(action.invoiceNumber,"certificate")
                }

                is ViewBillListAction.OpenEdit -> {
                    onEditInvoice(action.invoiceId)
                }

                is ViewBillListAction.ShowError -> {
                    showToast(action.message)
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        when {

            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            state.invoiceList.isEmpty() -> {
                Text(
                    text = stringResource(R.string.invoices_empty),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> {

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {

                    items(state.invoiceList) { invoice ->

                        InvoiceCard(
                            invoice = invoice,
                            onViewBill = {
                                viewModel.onEvent(
                                    ViewBillListEvent.OnViewBillClick(invoice)
                                )
                            },
                            onViewChallan = {
                                viewModel.onEvent(
                                    ViewBillListEvent.OnViewChallanClick(invoice)
                                )
                            },
                            onViewCertificate = {
                                viewModel.onEvent(
                                    ViewBillListEvent.OnViewCertificateClick(invoice)
                                )
                            },
                            onDownloadAll = {
                                downloadNumber = invoice.invoiceNumber
                                downloadAll()
                            },
                            onEdit = {
                                viewModel.onEvent(
                                    ViewBillListEvent.OnEditClick(invoice)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
