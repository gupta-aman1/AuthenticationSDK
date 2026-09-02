package com.example.jmd.features.invoice.domain.repository.model

data class CustomerSuggestion(
    val id: Int,
    val name: String,
    val phone: String,
    val address: String,
    val gstin: String,
    val stateId: String,
    val stateName: String
)
