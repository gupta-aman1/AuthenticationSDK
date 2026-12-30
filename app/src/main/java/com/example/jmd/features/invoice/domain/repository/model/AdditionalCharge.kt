package com.example.jmd.features.invoice.domain.repository.model

import kotlinx.serialization.Serializable

/** Freight, packaging etc. Its amount is taxed along with the items. */
@Serializable
data class AdditionalCharge(
    val type: String,
    val amount: Double
)

/** Added to the items total to get the taxable value. */
fun List<AdditionalCharge>.totalAmount(): Double = sumOf { it.amount }
