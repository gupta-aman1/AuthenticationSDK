package com.example.jmd.features.invoice.domain.repository.model

import kotlinx.serialization.Serializable

@Serializable
data class InvoiceResponse(
    val message: String,
    val status: String
)