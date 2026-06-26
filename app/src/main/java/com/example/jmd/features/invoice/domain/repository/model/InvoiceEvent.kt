package com.example.jmd.features.invoice.domain.repository.model

import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState

sealed class InvoiceEvent {

    data class SetCustomer(val customer: CustomerFormState) : InvoiceEvent()

    data class AddItem(val item: InvoiceItem) : InvoiceEvent()

    data class RemoveItem(val item: InvoiceItem) : InvoiceEvent()

    object NextStep : InvoiceEvent()

    object PreviousStep : InvoiceEvent()
}