package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.localization.UiText
import com.example.core.localization.asString
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
import com.example.jmd.features.invoice.domain.InvoiceField
import com.example.jmd.features.invoice.domain.InvoiceProblem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceTax
import com.example.jmd.features.invoice.presentation.create_bill.component.showWhen
import com.example.jmd.features.invoice.domain.repository.model.totalAmount
import com.example.jmd.features.invoice.presentation.create_bill.component.EmptyHint
import com.example.jmd.features.invoice.presentation.create_bill.component.FormField
import com.example.jmd.features.invoice.presentation.create_bill.component.InvoiceItemCard
import com.example.jmd.features.invoice.presentation.create_bill.component.SectionCard
import com.example.jmd.features.invoice.presentation.create_bill.component.SummaryRow
import com.example.jmd.utils.NumberFormatter

@Composable
fun ItemStep(
    items: List<InvoiceItem>,
    charges: List<AdditionalCharge>,
    subtotal: Double,
    taxableValue: Double,
    tax: Double,
    total: Double,
    selectedTax: Int?,
    isRoundOffEnabled: Boolean,
    onTaxSelected: (Int) -> Unit,
    onRoundOffToggle: (Boolean) -> Unit,
    onAddItem: (InvoiceItem) -> Unit,
    onUpdateItem: (Int, InvoiceItem) -> Unit,
    onRemoveItem: (Int) -> Unit,
    chargesSection: @Composable (badge: String) -> Unit,
    problems: List<InvoiceProblem> = emptyList(),
    problemToShow: InvoiceProblem? = null,
    onProblemShown: () -> Unit = {}
) {

    val resources = LocalResources.current

    var itemName by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    // null = add mode, warna us index ka item edit ho raha hai
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    val isEditing = editingIndex != null

    fun clearForm() {
        itemName = ""
        qty = ""
        price = ""
        unit = ""
        hsn = ""
        editingIndex = null
    }

    fun startEditing(index: Int) {
        val item = items[index]
        itemName = item.name
        hsn = item.hsn
        unit = item.unit
        qty = NumberFormatter.formatQuantity(item.qty)
        price = NumberFormatter.formatQuantity(item.price)
        editingIndex = index
    }

    /** Edit ho rahe item ki kami, jab tak user use bhar na de. */
    fun errorFor(field: InvoiceField, isFilled: Boolean): UiText? =
        problems.firstOrNull { it.field == field && it.itemIndex == editingIndex }
            ?.takeUnless { isFilled }?.message

    val scrollState = rememberScrollState()

    LaunchedEffect(problemToShow) {

        if (problemToShow == null || problemToShow.field == InvoiceField.GST_RATE) return@LaunchedEffect

        // Adhoora likha hua naya item overwrite na ho
        val isFormEmpty = listOf(itemName, hsn, qty, unit, price).all { it.isBlank() }
        val index = problemToShow.itemIndex

        if (index != null && index in items.indices && (isEditing || isFormEmpty)) startEditing(index)

        scrollState.animateScrollTo(0)
        onProblemShown()
    }

    val canAdd = itemName.isNotBlank() &&
            (qty.toDoubleOrNull() ?: 0.0) > 0.0 &&
            (price.toDoubleOrNull() ?: 0.0) > 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // ── 1. Add item ─────────────────────────────────────────
        SectionCard(
            title = stringResource(if (isEditing) R.string.item_edit else R.string.item_add),
            subtitle = stringResource(if (isEditing) R.string.item_edit_hint else R.string.item_add_hint),
            badge = "1"
        ) {

            FormField(
                label = stringResource(R.string.item_name),
                value = itemName,
                onValueChange = { itemName = it },
                placeholder = stringResource(R.string.example_item),
                error = errorFor(InvoiceField.ITEM_DESCRIPTION, itemName.isNotBlank())?.asString()
            )

            FormField(
                label = stringResource(R.string.field_hsn_sac),
                value = hsn,
                onValueChange = { hsn = it },
                placeholder = "7216",
                error = errorFor(InvoiceField.ITEM_HSN, hsn.isNotBlank())?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                FormField(
                    label = stringResource(R.string.item_qty),
                    value = qty,
                    onValueChange = { qty = it },
                    error = errorFor(InvoiceField.ITEM_QUANTITY, (qty.toDoubleOrNull() ?: 0.0) > 0.0)?.asString(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f)
                )

                FormField(
                    label = stringResource(R.string.field_unit),
                    value = unit,
                    onValueChange = { unit = it.uppercase() },
                    placeholder = "NOS",
                    error = errorFor(InvoiceField.ITEM_UNIT, unit.isNotBlank())?.asString(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        capitalization = KeyboardCapitalization.Characters
                    ),
                    modifier = Modifier.weight(1f)
                )

                FormField(
                    label = stringResource(R.string.field_rate),
                    value = price,
                    onValueChange = { price = it },
                    error = errorFor(InvoiceField.ITEM_RATE, (price.toDoubleOrNull() ?: 0.0) > 0.0)?.asString(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                if (isEditing) {

                    OutlinedButton(
                        onClick = { clearForm() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Button(
                    onClick = {

                        val edited = InvoiceItem(
                            name = itemName,
                            qty = qty.toDoubleOrNull() ?: 0.0,
                            price = price.toDoubleOrNull() ?: 0.0,
                            unit = unit,
                            hsn = hsn
                        )

                        val index = editingIndex

                        if (index != null) {
                            onUpdateItem(index, edited)
                        } else {
                            onAddItem(edited)
                        }

                        clearForm()
                    },
                    enabled = canAdd,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isEditing) {
                            Icons.Default.Check
                        } else {
                            Icons.Default.Add
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(if (isEditing) R.string.item_update else R.string.item_add),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }

        // ── 2. Added items ──────────────────────────────────────
        SectionCard(
            title = stringResource(R.string.items_added),
            subtitle = if (items.isEmpty()) {
                stringResource(R.string.items_none)
            } else {
                pluralStringResource(R.plurals.items_added_count, items.size, items.size)
            },
            badge = "2"
        ) {

            if (items.isEmpty()) {

                EmptyHint(
                    text = stringResource(R.string.items_none_hint),
                    icon = Icons.Default.Inventory2
                )

            } else {

                // Parent scroll ke andar hai isliye LazyColumn nahi —
                // items ki ginti chhoti hoti hai, seedha render kar rahe hain
                items.forEachIndexed { index, item ->

                    InvoiceItemCard(
                        item = item,
                        isEditing = editingIndex == index,
                        problem = problems.filter { it.itemIndex == index }
                            .takeIf { it.isNotEmpty() }
                            ?.joinToString { resources.getString(it.field.label) }
                            ?.let { stringResource(R.string.item_please_fill, it) },
                        onEdit = { startEditing(index) },
                        onRemove = {
                            onRemoveItem(index)
                            // list shift ho jaati hai, isliye edit mode reset
                            clearForm()
                        }
                    )
                }
            }
        }

        // ── 3. Additional charges ───────────────────────────────
        chargesSection("3")

        // ── 4. Tax + totals ─────────────────────────────────────
        SectionCard(
            title = stringResource(R.string.tax_and_total),
            subtitle = stringResource(R.string.gst_rate_hint),
            badge = "4",
            modifier = Modifier.showWhen(
                problemToShow?.field == InvoiceField.GST_RATE,
                onProblemShown
            )
        ) {

            Text(
                text = stringResource(R.string.gst_rate),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                InvoiceTax.SLABS.forEach { rate ->

                    TaxChip(
                        rate = rate,
                        selected = selectedTax == rate,
                        onClick = { onTaxSelected(rate) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedTax == null || problems.any { it.field == InvoiceField.GST_RATE }) {
                Text(
                    text = stringResource(R.string.gst_rate_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SummaryRow(
                label = stringResource(R.string.subtotal),
                value = "₹ ${"%.2f".format(subtotal)}"
            )

            if (charges.isNotEmpty()) {

                SummaryRow(
                    label = stringResource(R.string.charges),
                    value = "₹ ${"%.2f".format(charges.totalAmount())}"
                )

                SummaryRow(
                    label = stringResource(R.string.taxable_amount),
                    value = "₹ ${"%.2f".format(taxableValue)}"
                )
            }

            SummaryRow(
                label = stringResource(R.string.gst_amount, selectedTax ?: 0),
                value = "₹ ${"%.2f".format(tax)}"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(modifier = Modifier.weight(1f)) {

                    Text(
                        text = stringResource(R.string.round_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = stringResource(R.string.round_off_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = isRoundOffEnabled,
                    onCheckedChange = onRoundOffToggle
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SummaryRow(
                label = stringResource(R.string.total),
                value = "₹ ${"%.2f".format(total)}",
                emphasized = true
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TaxChip(
    rate: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {

        Text(
            text = "$rate%",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
