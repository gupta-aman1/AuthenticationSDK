package com.example.jmd.features.invoice.presentation.create_bill.component


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.utils.NumberFormatter

@Composable
fun InvoiceItemCard(
    item: InvoiceItem,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    isEditing: Boolean = false,
    problem: String? = null
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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

            val hsn = stringResource(R.string.item_hsn_value, item.hsn)

            Column(modifier = Modifier.weight(1f)) {

                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = buildString {
                        append(NumberFormatter.formatQuantity(item.qty))
                        if (item.unit.isNotBlank()) append(" ${item.unit}")
                        append(" × ₹${NumberFormatter.formatRate(item.price)}")
                        if (item.hsn.isNotBlank()) append("  •  $hsn")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (problem != null) {
                    Text(
                        text = problem,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = "₹ ${"%.2f".format(item.qty * item.price)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp)
            )

            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.action_edit_named, item.name),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onEdit() }
                    .padding(4.dp)
                    .size(20.dp)
            )

            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = stringResource(R.string.action_remove_named, item.name),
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
