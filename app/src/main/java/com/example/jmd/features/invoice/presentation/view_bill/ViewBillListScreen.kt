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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jmd.R
import com.example.jmd.features.invoice.presentation.view_bill.components.InvoiceCard


@Composable
fun ViewBillListScreen(
    viewModel: ViewBillListViewModel = hiltViewModel(),
    onOpenPdf: (String, String) -> Unit,
    onEditInvoice: (Int) -> Unit,
    showToast: (String) -> Unit
) {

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
