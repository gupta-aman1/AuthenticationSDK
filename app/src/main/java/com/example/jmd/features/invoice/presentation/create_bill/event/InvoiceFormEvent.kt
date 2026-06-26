package com.example.jmd.features.invoice.presentation.create_bill.event

sealed class InvoiceFormEvent {
    data class InvoiceNumberChanged(val value: String) : InvoiceFormEvent()
    data class InvoiceDateChanged(val value: String) : InvoiceFormEvent()
    data class ChallanNumberChanged(val value: String) : InvoiceFormEvent()
    data class ChallanDateChanged(val value: String) : InvoiceFormEvent()
    data class PoNumberChanged(val value: String) : InvoiceFormEvent()
    data class PoDateChanged(val value: String) : InvoiceFormEvent()
    data class TransportationChanged(val value: String) : InvoiceFormEvent()
    data class WeightChanged(val value: String) : InvoiceFormEvent()
}