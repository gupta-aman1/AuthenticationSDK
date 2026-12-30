package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.jmd.R


@Composable
fun TaxSelectionDialog(
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {

    val options = listOf(5, 18, 28)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gst_rate_select)) },
        text = {
            Column {
                options.forEach { tax ->

                    Text(
                        text = "$tax %",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(tax) }
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {}
    )
}