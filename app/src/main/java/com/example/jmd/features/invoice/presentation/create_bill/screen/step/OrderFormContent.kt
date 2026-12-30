package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ui.components.DateField
import com.example.jmd.features.invoice.domain.InvoiceField
import com.example.jmd.features.invoice.domain.repository.InvoiceNumberGenerator
import com.example.jmd.features.invoice.presentation.create_bill.component.FormField
import com.example.jmd.features.invoice.presentation.create_bill.component.SectionCard
import com.example.jmd.features.invoice.presentation.create_bill.component.showWhen
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState

@Composable
fun OrderFormContent(
    state: OrderFormState,
    onEvent: (InvoiceFormEvent) -> Unit,
    fieldToShow: InvoiceField? = null,
    onFieldShown: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        SectionCard(
            title = "Invoice",
            subtitle = "Bill ka number aur date",
            badge = "1"
        ) {

            // Sirf naye bill me; edit me null rehta hai
            state.previousInvoiceNumber?.let { previous ->
                Text(
                    text = "Previous Invoice No.: ${previous.ifEmpty { "None" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FormField(
                label = "Invoice Number",
                value = state.invoiceNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.InvoiceNumberChanged(it))
                },
                placeholder = InvoiceNumberGenerator.FIRST_INVOICE_NUMBER,
                error = state.invoiceNumberError,
                leadingIcon = Icons.Default.Receipt
            )

            DateField(
                label = "Invoice Date",
                value = state.invoiceDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.InvoiceDateChanged(it))
                }
            )
        }

        SectionCard(
            title = "Delivery Challan",
            subtitle = "Invoice se apne aap bhar jaata hai",
            badge = "2"
        ) {

            FormField(
                label = "Challan Number",
                value = state.challanNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.ChallanNumberChanged(it))
                },
                placeholder = "Invoice number jaisa",
                error = state.challanNumberError,
                leadingIcon = Icons.Default.Description
            )

            DateField(
                label = "Challan Date",
                value = state.challanDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.ChallanDateChanged(it))
                }
            )

            Text(
                text = "Note: invoice number badalne par challan number bhi badlega, " +
                        "jab tak aap challan number khud na badlein.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(
            title = "Purchase Order",
            subtitle = "Customer ka PO reference",
            badge = "3"
        ) {

            FormField(
                label = "PO Number",
                value = state.poNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.PoNumberChanged(it))
                },
                error = state.poNumberError,
                leadingIcon = Icons.Default.ShoppingCart,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.PO_NUMBER, onFieldShown)
            )

            DateField(
                label = "PO Date",
                value = state.poDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.PoDateChanged(it))
                },
                error = state.poDateError,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.PO_DATE, onFieldShown)
            )
        }

        SectionCard(
            title = "Transport",
            subtitle = "Maal kaise ja raha hai",
            badge = "4"
        ) {

            FormField(
                label = "Transportation",
                value = state.transportation,
                onValueChange = {
                    onEvent(InvoiceFormEvent.TransportationChanged(it))
                },
                placeholder = "By Road",
                leadingIcon = Icons.Default.LocalShipping
            )

            FormField(
                label = "Weight (approx)",
                value = state.weightApprox,
                onValueChange = {
                    onEvent(InvoiceFormEvent.WeightChanged(it))
                },
                placeholder = "250 KG",
                leadingIcon = Icons.Default.Scale,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}
