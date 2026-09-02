package com.example.jmd.features.invoice.presentation.create_bill.component


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.utils.NumberFormatter

@Composable
fun InvoiceItemCard(
    item: InvoiceItem,
    onRemove: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Text(item.name)

            Text("${NumberFormatter.formatQuantity(item.qty)} x ${NumberFormatter.formatRate(item.price)}")

            Text("₹ ${"%.2f".format(item.qty * item.price)}")

            Text(
                text = "❌",
                modifier = Modifier
                    .clickable {
                        onRemove()
                    }
            )
        }
    }
}