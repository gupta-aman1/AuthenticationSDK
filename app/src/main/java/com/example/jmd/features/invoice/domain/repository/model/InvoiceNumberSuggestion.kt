package com.example.jmd.features.invoice.domain.repository.model

/** [previous] is the latest saved invoice number, null when nothing is saved yet. */
data class InvoiceNumberSuggestion(
    val previous: String?,
    val next: String
)
