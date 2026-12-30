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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.localization.asString
import com.example.core.ui.components.DateField
import com.example.jmd.R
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
            title = stringResource(R.string.invoice),
            subtitle = stringResource(R.string.invoice_hint),
            badge = "1"
        ) {

            // Sirf naye bill me; edit me null rehta hai
            state.previousInvoiceNumber?.let { previous ->
                Text(
                    text = stringResource(
                        R.string.invoice_previous_number,
                        previous.ifEmpty { stringResource(R.string.invoice_previous_none) }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FormField(
                label = stringResource(R.string.invoice_number),
                value = state.invoiceNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.InvoiceNumberChanged(it))
                },
                placeholder = InvoiceNumberGenerator.FIRST_INVOICE_NUMBER,
                error = state.invoiceNumberError?.asString(),
                leadingIcon = Icons.Default.Receipt
            )

            DateField(
                label = stringResource(R.string.invoice_date),
                value = state.invoiceDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.InvoiceDateChanged(it))
                }
            )
        }

        SectionCard(
            title = stringResource(R.string.challan),
            subtitle = stringResource(R.string.challan_hint),
            badge = "2"
        ) {

            FormField(
                label = stringResource(R.string.challan_number),
                value = state.challanNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.ChallanNumberChanged(it))
                },
                placeholder = stringResource(R.string.challan_number_placeholder),
                error = state.challanNumberError?.asString(),
                leadingIcon = Icons.Default.Description
            )

            DateField(
                label = stringResource(R.string.challan_date),
                value = state.challanDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.ChallanDateChanged(it))
                }
            )

            Text(
                text = stringResource(R.string.challan_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(
            title = stringResource(R.string.purchase_order),
            subtitle = stringResource(R.string.purchase_order_hint),
            badge = "3"
        ) {

            FormField(
                label = stringResource(R.string.field_po_number),
                value = state.poNumber,
                onValueChange = {
                    onEvent(InvoiceFormEvent.PoNumberChanged(it))
                },
                error = state.poNumberError?.asString(),
                leadingIcon = Icons.Default.ShoppingCart,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.PO_NUMBER, onFieldShown)
            )

            DateField(
                label = stringResource(R.string.field_po_date),
                value = state.poDate,
                onDateSelected = {
                    onEvent(InvoiceFormEvent.PoDateChanged(it))
                },
                error = state.poDateError?.asString(),
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.PO_DATE, onFieldShown)
            )
        }

        SectionCard(
            title = stringResource(R.string.transport),
            subtitle = stringResource(R.string.transport_hint),
            badge = "4"
        ) {

            FormField(
                label = stringResource(R.string.transportation),
                value = state.transportation,
                onValueChange = {
                    onEvent(InvoiceFormEvent.TransportationChanged(it))
                },
                placeholder = stringResource(R.string.example_transportation),
                leadingIcon = Icons.Default.LocalShipping
            )

            FormField(
                label = stringResource(R.string.weight_approx),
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
