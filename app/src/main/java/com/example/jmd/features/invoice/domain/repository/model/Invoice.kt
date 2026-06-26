package com.example.jmd.features.invoice.domain.repository.model

data class Invoice(
    val id: Int,
    val invoiceNumber: String,
    val invoiceDate: String,
    val totalAmount: Double,
    val billPath: String? =null,
    val challanPath: String? = null,
    val certificatePath: String? = null
)
