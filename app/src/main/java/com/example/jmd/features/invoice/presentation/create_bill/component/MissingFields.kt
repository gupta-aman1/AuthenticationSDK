package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.core.localization.UiText
import com.example.core.localization.asString
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.InvoiceField
import com.example.jmd.features.invoice.domain.InvoiceProblem
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState

@Composable
fun MissingFieldsDialog(
    problems: List<InvoiceProblem>,
    isEditMode: Boolean,
    onFill: () -> Unit,
    onGenerateAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.missing_title)) },
        text = {
            // A bill with many items can have a long list.
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(stringResource(R.string.missing_text))
                problems.forEach { Text("•  ${it.label.asString()}") }
            }
        },
        confirmButton = {
            TextButton(onClick = onFill) { Text(stringResource(R.string.missing_fill)) }
        },
        dismissButton = {
            TextButton(onClick = onGenerateAnyway) {
                Text(
                    stringResource(
                        if (isEditMode) R.string.missing_update_anyway else R.string.missing_generate_anyway
                    )
                )
            }
        }
    )
}

/** Scrolls to this field once when it is the one the user has to fill. */
@Composable
fun Modifier.showWhen(isTarget: Boolean, onShown: () -> Unit): Modifier {

    val requester = remember { BringIntoViewRequester() }

    LaunchedEffect(isTarget) {
        if (isTarget) {
            // The step may have just opened, so wait until it has a layout.
            withFrameNanos {}
            requester.bringIntoView()
            onShown()
        }
    }
    return bringIntoViewRequester(requester)
}

fun CustomerFormState.withProblems(problems: List<InvoiceProblem>) = copy(
    gstinError = problems.messageFor(InvoiceField.BUYER_GSTIN) ?: gstinError,
    nameError = problems.messageFor(InvoiceField.BUYER_NAME) ?: nameError,
    addressError = problems.messageFor(InvoiceField.BUYER_ADDRESS) ?: addressError,
    stateError = problems.messageFor(InvoiceField.BUYER_STATE) ?: stateError,
    consigneeState = consigneeState.copy(
        nameError = problems.messageFor(InvoiceField.CONSIGNEE_NAME) ?: consigneeState.nameError,
        addressError = problems.messageFor(InvoiceField.CONSIGNEE_ADDRESS) ?: consigneeState.addressError,
        stateError = problems.messageFor(InvoiceField.CONSIGNEE_STATE) ?: consigneeState.stateError
    )
)

fun OrderFormState.withProblems(problems: List<InvoiceProblem>) = copy(
    poNumberError = problems.messageFor(InvoiceField.PO_NUMBER),
    poDateError = problems.messageFor(InvoiceField.PO_DATE)
)

private fun List<InvoiceProblem>.messageFor(field: InvoiceField): UiText? = firstOrNull { it.field == field }?.message
