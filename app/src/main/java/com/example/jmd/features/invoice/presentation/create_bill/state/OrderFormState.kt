package com.example.jmd.features.invoice.presentation.create_bill.state

data class OrderFormState(
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val challanNumber: String = "",
    val challanDate: String = "",
    val poNumber: String = "",
    val poDate: String = "",
    val transportation: String = "",
    val weightApprox: String = "",

    // Naye bill me hi set hota hai: null = edit/loading, "" = abhi koi bill saved nahi
    val previousInvoiceNumber: String? = null,

    // false jab user challan number khud badal de, taaki wo overwrite na ho
    val challanFollowsInvoice: Boolean = true,

    // validation fields
    val invoiceNumberError: String? = null,
    val challanNumberError: String? = null,
    val poNumberError: String? = null,
    val poDateError: String? = null
)