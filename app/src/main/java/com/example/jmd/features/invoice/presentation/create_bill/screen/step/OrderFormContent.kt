package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.ui.components.AppTextField
import com.example.core.ui.components.DateField
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState

@Composable
fun OrderFormContent(
    state: OrderFormState,
    onEvent: (InvoiceFormEvent) -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        AppTextField(
            label = "Invoice Number",
            value = state.invoiceNumber,
            onValueChange = {
                onEvent(InvoiceFormEvent.InvoiceNumberChanged(it))
            }
        )

        DateField(
            label = "Invoice Date",
            value = state.invoiceDate,
            onDateSelected = {
                onEvent(InvoiceFormEvent.InvoiceDateChanged(it))
            }
        )

        AppTextField(
            label = "Challan Number",
            value = state.challanNumber,
            onValueChange = {
                onEvent(InvoiceFormEvent.ChallanNumberChanged(it))
            }
        )

        DateField(
            label = "Challan Date",
            value = state.challanDate,
            onDateSelected = {
                onEvent(InvoiceFormEvent.ChallanDateChanged(it))
            }
        )

        AppTextField(
            label = "PO Number",
            value = state.poNumber,
            onValueChange = {
                onEvent(InvoiceFormEvent.PoNumberChanged(it))
            }
        )

        DateField(
            label = "PO Date",
            value = state.poDate,
            onDateSelected = {
                onEvent(InvoiceFormEvent.PoDateChanged(it))
            }
        )

        AppTextField(
            label = "Transportation",
            value = state.transportation,
            onValueChange = {
                onEvent(InvoiceFormEvent.TransportationChanged(it))
            }
        )

        AppTextField(
            label = "Weight Approx",
            value = state.weightApprox,
            onValueChange = {
                onEvent(InvoiceFormEvent.WeightChanged(it))
            }
        )
    }
}