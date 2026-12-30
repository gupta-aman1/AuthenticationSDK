package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem

/** Values used to open the create-invoice form already filled in. */
data class InvoicePrefill(
    val customer: CustomerFormState,
    val order: OrderFormState,
    val items: List<InvoiceItem>,
    val taxRate: Int?
)
