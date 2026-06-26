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

            Text("${item.qty} x ${item.price}")

            Text("₹ ${item.qty * item.price}")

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