package com.example.jmd.features.poscan.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.localization.UiText
import com.example.core.localization.asString
import com.example.core.model.StateModel
import com.example.core.ui.components.DateField
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.InvoiceTax
import com.example.jmd.features.invoice.presentation.create_bill.component.FormField
import com.example.jmd.features.invoice.presentation.create_bill.component.SectionCard
import com.example.jmd.features.invoice.presentation.create_bill.component.StateDropdown
import com.example.jmd.features.invoice.presentation.create_bill.component.SummaryRow
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.ocr.PageReader

@Composable
fun ReviewPane(
    review: PoReview,
    states: List<StateModel>,
    onChange: ((PoReview) -> PoReview) -> Unit,
    onBuyerLinkChange: (BuyerLink, Boolean) -> Unit,
    onItemChange: (Int, (ReviewItem) -> ReviewItem) -> Unit,
    onAddItem: () -> Unit,
    onRemoveItem: (Int) -> Unit,
    onUseCustomer: (CustomerSuggestion) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Notices(review)

            SectionCard(title = stringResource(R.string.purchase_order)) {

                ReviewTextField(stringResource(R.string.field_po_number), review.poNumber, KeyboardType.Number) { value ->
                    // A PO number never contains letters.
                    onChange { it.copy(poNumber = it.poNumber.edit(value.filter { char -> char in '0'..'9' })) }
                }

                DateField(
                    label = stringResource(R.string.field_po_date),
                    value = review.poDate.value,
                    onDateSelected = { value -> onChange { it.copy(poDate = it.poDate.edit(value)) } },
                    error = problemWith(review.poDate)?.asString()
                )
            }

            if (review.customerMatches.isNotEmpty()) {
                CustomerMatches(review.customerMatches, onUseCustomer)
            }

            PartySection(R.string.review_buyer, R.string.review_buyer_hint, R.string.buyer_name, review.buyer, states, { change ->
                onChange { it.copy(buyer = change(it.buyer)) }
            })

            PartySection(R.string.review_consignee, R.string.review_consignee_hint, R.string.consignee_name, review.consignee, states, { change ->
                onChange { it.copy(consignee = change(it.consignee)) }
            }) {
                BuyerLinks(review.buyerLinks.keys, onBuyerLinkChange)
            }

            review.items.forEachIndexed { index, item ->
                key(item.id) {
                    ItemSection(
                        number = index + 1,
                        item = item,
                        onChange = { change -> onItemChange(item.id, change) },
                        onRemove = { onRemoveItem(item.id) }
                    )
                }
            }

            OutlinedButton(
                onClick = onAddItem,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringResource(R.string.review_item_add), Modifier.padding(start = 6.dp))
            }

            SectionCard(title = stringResource(R.string.gst_rate), subtitle = stringResource(R.string.review_gst_hint)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InvoiceTax.SLABS.forEach { rate ->
                        FilterChip(
                            selected = review.taxRate == rate,
                            onClick = { onChange { it.copy(taxRate = rate) } },
                            label = { Text("$rate%") }
                        )
                    }
                }
            }

            if (review.otherFields.isNotEmpty()) OtherDetails(review)
        }

        Button(
            onClick = onConfirm,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(50.dp)
        ) {
            Text(stringResource(R.string.review_confirm), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Notices(review: PoReview) {

    val duplicate = review.existingInvoices.takeIf { it.isNotEmpty() }
        ?.let { UiText(R.string.review_duplicate_notice, it.joinToString()) }

    val check = review.fieldsToCheck.takeIf { it > 0 }
        ?.let { UiText(R.string.review_check_red) }

    val notices = listOfNotNull(duplicate, check) + review.warnings
    if (notices.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        notices.forEach {
            Text(
                it.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun CustomerMatches(matches: List<CustomerSuggestion>, onUse: (CustomerSuggestion) -> Unit) {
    SectionCard(
        title = stringResource(R.string.review_customer_found),
        subtitle = stringResource(R.string.review_customer_found_hint)
    ) {
        matches.forEach { customer ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { onUse(customer) }
                    .padding(12.dp)
            ) {
                Text(customer.name, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf(customer.gstin, customer.address, customer.stateName)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun PartySection(
    @StringRes title: Int,
    @StringRes subtitle: Int,
    @StringRes nameLabel: Int,
    party: ReviewParty,
    states: List<StateModel>,
    onChange: ((ReviewParty) -> ReviewParty) -> Unit,
    footer: @Composable () -> Unit = {}
) {
    SectionCard(title = stringResource(title), subtitle = stringResource(subtitle)) {

        ReviewTextField(stringResource(nameLabel), party.name) { value ->
            onChange { it.copy(name = it.name.edit(value)) }
        }
        ReviewTextField(stringResource(R.string.field_gstin), party.gstin) { value ->
            onChange { it.copy(gstin = it.gstin.edit(value.uppercase())) }
        }
        ReviewTextField(stringResource(R.string.field_phone), party.phone, KeyboardType.Phone) { value ->
            onChange { it.copy(phone = it.phone.edit(value)) }
        }
        ReviewTextField(stringResource(R.string.field_address), party.address, singleLine = false) { value ->
            onChange { it.copy(address = it.address.edit(value)) }
        }
        StateDropdown(
            stateList = states,
            selectedState = party.state,
            onStateSelected = { selected -> onChange { it.copy(state = selected, isStateFromPin = false, stateNote = null) } }
        )
        party.stateNote?.let {
            Text(
                it.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        footer()
    }
}

@Composable
private fun BuyerLinks(linked: Set<BuyerLink>, onChange: (BuyerLink, Boolean) -> Unit) {
    Column {
        BuyerLink.entries.forEach { link ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(
                        value = link in linked,
                        role = Role.Checkbox,
                        onValueChange = { onChange(link, it) }
                    )
            ) {
                Checkbox(checked = link in linked, onCheckedChange = null)
                Text(stringResource(link.label), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ItemSection(
    number: Int,
    item: ReviewItem,
    onChange: ((ReviewItem) -> ReviewItem) -> Unit,
    onRemove: () -> Unit
) {
    SectionCard(
        title = stringResource(R.string.review_item, number),
        subtitle = item.code?.let { stringResource(R.string.review_item_code, it) },
        headerTrailing = {
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.review_item_remove, number))
            }
        }
    ) {
        ReviewTextField(stringResource(R.string.field_description), item.description, singleLine = false) { value ->
            onChange { it.copy(description = it.description.edit(value)) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReviewTextField(stringResource(R.string.field_hsn_sac), item.hsn, KeyboardType.Number, Modifier.weight(1f)) { value ->
                onChange { it.copy(hsn = it.hsn.edit(value)) }
            }
            ReviewTextField(stringResource(R.string.field_unit), item.unit, modifier = Modifier.weight(1f)) { value ->
                onChange { it.copy(unit = it.unit.edit(value.uppercase())) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReviewTextField(stringResource(R.string.field_quantity), item.quantity, KeyboardType.Decimal, Modifier.weight(1f)) { value ->
                onChange { it.copy(quantity = it.quantity.edit(value)) }
            }
            ReviewTextField(stringResource(R.string.field_rate), item.rate, KeyboardType.Decimal, Modifier.weight(1f)) { value ->
                onChange { it.copy(rate = it.rate.edit(value)) }
            }
        }

        item.printedAmount?.let { SummaryRow(label = stringResource(R.string.review_item_amount), value = "₹ $it") }
    }
}

/** Read from the PO for reference; the invoice has no fields for these. */
@Composable
private fun OtherDetails(review: PoReview) {
    SectionCard(title = stringResource(R.string.review_other), subtitle = stringResource(R.string.review_other_hint)) {
        review.otherFields.forEach { (field, extracted) ->
            Column {
                Text(
                    stringResource(
                        R.string.review_other_field,
                        stringResource(field.label), PageReader.percent(extracted.confidence)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (extracted.status == FieldStatus.OK) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                Text(extracted.value, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            stringResource(R.string.review_signature_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReviewTextField(
    label: String,
    field: ReviewField,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    FormField(
        label = label,
        value = field.value,
        onValueChange = onValueChange,
        modifier = modifier,
        helper = when {
            field.source == null && field.value.isBlank() -> stringResource(R.string.review_not_found)
            field.source != null && !field.isEdited ->
                stringResource(R.string.review_confidence, PageReader.percent(field.source.confidence))
            else -> null
        },
        error = problemWith(field)?.asString(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = singleLine
    )
}

private fun problemWith(field: ReviewField): UiText? = when {
    !field.needsReview -> null
    field.source == null -> field.missingNote
    else -> field.source.note ?: UiText(R.string.review_please_check, PageReader.percent(field.source.confidence))
}
