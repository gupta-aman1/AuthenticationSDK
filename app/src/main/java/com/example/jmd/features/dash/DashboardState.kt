package com.example.jmd.features.dash

import com.example.jmd.features.invoice.domain.repository.model.Invoice

data class DashboardState(
    val isLoading: Boolean = false,
    val error: String? = null,

    val totalInvoices: Int = 0,
    val thisMonthInvoices: Int = 0,

    val totalValue: Double = 0.0,
    val thisMonthValue: Double = 0.0,

    val recentInvoices: List<Invoice> = emptyList(),
    val financialYear: String = ""
)
