package com.example.jmd.features.invoice.presentation.view_bill

import com.example.jmd.features.invoice.domain.repository.model.Invoice

data class ViewBillListState(
    val isLoading: Boolean = false,
    val invoiceList: List<Invoice> = emptyList(),
    val error: String? = null
)
