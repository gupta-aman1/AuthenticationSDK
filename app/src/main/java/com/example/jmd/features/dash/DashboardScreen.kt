package com.example.jmd.features.dash

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun DashboardScreen(
    onCreateInvoice: () -> Unit,
    onViewInvoice: () -> Unit,
) {

    Column {

        Text("Dashboard")

        Button(
            onClick = onCreateInvoice
        ) {
            Text("Create Invoice")
        }


        Button(
            onClick = onViewInvoice
        ) {
            Text("View Invoice List")
        }
    }
}