package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep

data class InvoiceFormState(

    val step: InvoiceStep = InvoiceStep.CUSTOMER,

    val customer: CustomerFormState = CustomerFormState(),
    val order: OrderFormState = OrderFormState(),


    val stateList: List<StateModel> = emptyList(),
    val items: List<InvoiceItem> = emptyList(),
   // val isSameAsBuyer: Boolean = false,

    val selectedTax: Int? = null,

    val showTaxDialog: Boolean = false,

    val subtotal: Double = 0.0,
    val tax: Double = 0.0,
    val isRoundOffEnabled: Boolean = false,
    val roundOffAmount: Double = 0.0,
    val total: Double = 0.0
)