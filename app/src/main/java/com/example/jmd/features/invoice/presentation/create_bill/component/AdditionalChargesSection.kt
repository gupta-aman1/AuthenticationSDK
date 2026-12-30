package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.localization.asString
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
import com.example.jmd.features.invoice.domain.repository.model.totalAmount
import com.example.jmd.features.invoice.presentation.create_bill.state.ChargeFormState

/** Optional charges jo GST se pehle taxable value me jud jaate hain. */
@Composable
fun AdditionalChargesSection(
    charges: List<AdditionalCharge>,
    form: ChargeFormState,
    badge: String,
    onTypeSelected: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit
) {

    SectionCard(
        title = stringResource(R.string.charges),
        subtitle = stringResource(R.string.charges_hint),
        badge = badge
    ) {

        ChargeTypeDropdown(
            selectedType = form.type,
            onTypeSelected = onTypeSelected,
            error = form.typeError?.asString()
        )

        FormField(
            label = stringResource(R.string.charge_amount),
            value = form.amount,
            onValueChange = onAmountChange,
            error = form.amountError?.asString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

            if (form.isEditing) {

                OutlinedButton(
                    onClick = onCancelEdit,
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
                onClick = onSave,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (form.isEditing) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(
                        if (form.isEditing) R.string.action_update else R.string.charge_add
                    ),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        if (charges.isNotEmpty()) {

            charges.forEachIndexed { index, charge ->

                ChargeCard(
                    charge = charge,
                    isEditing = form.editingIndex == index,
                    onEdit = { onEdit(index) },
                    onRemove = { onRemove(index) }
                )
            }

            SummaryRow(
                label = stringResource(R.string.charges_total),
                value = "₹ ${"%.2f".format(charges.totalAmount())}"
            )
        }
    }
}

/**
 * The type is saved and printed on the bill in English. Only its name on the
 * screen is translated; a type without a translation is shown as it is.
 */
@Composable
private fun chargeTypeName(type: String): String {
    val index = stringArrayResource(R.array.additional_charge_types).indexOf(type)
    return stringArrayResource(R.array.additional_charge_type_names).getOrNull(index) ?: type
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChargeTypeDropdown(
    selectedType: String?,
    onTypeSelected: (String) -> Unit,
    error: String?
) {

    val types = stringArrayResource(R.array.additional_charge_types)
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {

        OutlinedTextField(
            value = selectedType?.let { chargeTypeName(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.charge_type)) },
            placeholder = { Text(stringResource(R.string.charge_type_placeholder)) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded)
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {

            types.forEach { type ->

                val isSelected = type == selectedType

                DropdownMenuItem(
                    text = {
                        Text(
                            text = chargeTypeName(type),
                            fontWeight = if (isSelected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    },
                    onClick = {
                        expanded = false
                        onTypeSelected(type)
                    }
                )
            }
        }
    }
}

/** InvoiceItemCard jaisa hi, bas type aur amount ke saath. */
@Composable
private fun ChargeCard(
    charge: AdditionalCharge,
    isEditing: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {

    val typeName = chargeTypeName(charge.type)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isEditing) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = typeName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "₹ ${"%.2f".format(charge.amount)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp)
            )

            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.action_edit_named, typeName),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onEdit() }
                    .padding(4.dp)
                    .size(20.dp)
            )

            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = stringResource(R.string.action_remove_named, typeName),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onRemove() }
                    .padding(4.dp)
                    .size(20.dp)
            )
        }
    }
}
