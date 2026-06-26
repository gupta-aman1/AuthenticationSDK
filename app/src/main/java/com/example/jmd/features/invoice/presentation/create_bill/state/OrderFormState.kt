package com.example.jmd.features.invoice.presentation.create_bill.state

data class OrderFormState(
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val challanNumber: String = "",
    val challanDate: String = "",
    val poNumber: String = "",
    val poDate: String = "",
    val transportation: String = "",
    val weightApprox: String = ""
)