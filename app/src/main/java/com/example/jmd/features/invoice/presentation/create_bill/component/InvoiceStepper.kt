package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep


@Composable
fun InvoiceStepper(current: InvoiceStep) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {

        StepItem("Customer", current == InvoiceStep.CUSTOMER)
        StepItem("Order Details", current == InvoiceStep.ORDER_DETAILS)

        StepItem("Items", current == InvoiceStep.ITEMS)

       // StepItem("Preview", current == InvoiceStep.PREVIEW)
    }
}


@Composable
fun StepItem(
    title: String,
    isActive: Boolean
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Circle indicator
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (isActive)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(12.dp)
        )

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}