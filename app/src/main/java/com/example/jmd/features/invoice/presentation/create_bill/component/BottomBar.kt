package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep

@Composable
fun BottomBar(
    step: InvoiceStep,
    onNext: () -> Unit,
    onBack: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        // Back Button
        if (step != InvoiceStep.CUSTOMER) {
            OutlinedButton(
                onClick = onBack
            ) {
                Text("Back")
            }
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }

        // Next / Generate Button
        Button(
            onClick = onNext
        ) {
            Text("Next")
                ///when (step) {
                 //   InvoiceStep.PREVIEW -> "Generate Invoice"

                //}
           // )
        }
    }
}