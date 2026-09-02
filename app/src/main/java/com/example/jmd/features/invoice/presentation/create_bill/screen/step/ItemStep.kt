package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ButtonDefaults
import com.example.jmd.features.invoice.presentation.create_bill.component.InvoiceItemCard
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem

@Composable
fun ItemStep(
    items: List<InvoiceItem>,
    subtotal: Double,
    tax: Double,
    total: Double,
    selectedTax: Int?,
    isRoundOffEnabled: Boolean,
    onTaxSelected: (Int) -> Unit,
    onRoundOffToggle: (Boolean) -> Unit,
    onAddItem: (InvoiceItem) -> Unit,
    onRemoveItem: (InvoiceItem) -> Unit
) {

    var itemName by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {

        Text(
            text = "Item Details",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = itemName,
            onValueChange = { itemName = it },
            label = { Text("Item Name") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = hsn,
            onValueChange = { hsn = it },
            label = { Text("HSN/SAC") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number
            ),
            singleLine = true

        )

        Spacer(Modifier.height(8.dp))

        Spacer(Modifier.height(8.dp))

        Row {

            OutlinedTextField(
                value = qty,
                onValueChange = { qty = it },
                label = { Text("Qty") },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            Spacer(Modifier.width(8.dp))

            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it.uppercase()},
                label = { Text("Unit") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text,capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.weight(1f),
                singleLine = true

            )

            Spacer(Modifier.width(8.dp))

            OutlinedTextField(
                value = price,
                onValueChange = { price = it },
                label = { Text("Price") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                val item = InvoiceItem(
                    name = itemName,
                    qty = qty.toDoubleOrNull() ?: 0.0,
                    price = price.toDoubleOrNull() ?: 0.0,
                    unit = unit,
                    hsn = hsn
                )

                onAddItem(item)

                itemName = ""
                qty = ""
                price = ""
                unit = ""
                hsn=""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Item")
        }

        Spacer(Modifier.height(20.dp))

        LazyColumn( modifier = Modifier.weight(1f)) {

            items(items) { item ->

                InvoiceItemCard(
                    item = item,
                    onRemove = { onRemoveItem(item) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        HorizontalDivider()

        Spacer(Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {

            Text(
                "Select GST Rate:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                listOf(5, 18, 28).forEach { rate ->
                    val isSelected = selectedTax == rate
                    Button(
                        onClick = { onTaxSelected(rate) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.padding(end = 8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("$rate%")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Subtotal:", modifier = Modifier.weight(1f))
                Text("₹ ${"%.2f".format(subtotal)}", fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Tax (${selectedTax ?: 0}%):", modifier = Modifier.weight(1f))
                Text("₹ ${"%.2f".format(tax)}", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Round Off:", modifier = Modifier.weight(1f))
                Switch(
                    checked = isRoundOffEnabled,
                    onCheckedChange = onRoundOffToggle
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Total:", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "₹ ${"%.2f".format(total)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
