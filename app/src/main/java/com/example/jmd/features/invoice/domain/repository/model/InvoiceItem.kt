package com.example.jmd.features.invoice.domain.repository.model

data class InvoiceItem(
    val name: String,
    val qty: Double,
    val price: Double,
    val unit: String,
    val hsn: String,
)