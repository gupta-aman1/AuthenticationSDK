package com.example.jmd.features.camera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.jmd.features.camera.ocr.models.ExtractedPO

@Composable
fun ResultPreview(data: ExtractedPO) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(16.dp)
    ) {

        Text("PO: ${data.poNumber ?: "-"}", color = Color.White)
        Text("Date: ${data.poDate ?: "-"}", color = Color.White)
        Text("Railway: ${data.railwayName ?: "-"}", color = Color.White)
        Text("Buyer: ${data.buyerName ?: "-"}", color = Color.White)
        Text("Description: ${data.description ?: "-"}", color = Color.White)
        Text("City: ${data.fromCity ?: "-"}", color = Color.White)
        Text("Consignee: ${data.consigneeName ?: "-"}", color = Color.White)
        Text("Qty: ${data.itemQty ?: "-"} ${data.itemUnit ?: ""}", color = Color.White)
        Text("Rate: ${data.basicRate ?: "-"}", color = Color.White)
        Text("Total: ${data.totalValue ?: "-"}", color = Color.White)
        Text("GST: ${data.gst ?: "-"}%", color = Color.White)
    }
}