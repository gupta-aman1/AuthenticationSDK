package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.domain.repository.model.totalAmount

data class InvoiceFormState(

    val step: InvoiceStep = InvoiceStep.CUSTOMER,

    val customer: CustomerFormState = CustomerFormState(),
    val order: OrderFormState = OrderFormState(),


    val stateList: List<StateModel> = emptyList(),
    val items: List<InvoiceItem> = emptyList(),
    val charges: List<AdditionalCharge> = emptyList(),
    val chargeForm: ChargeFormState = ChargeFormState(),
   // val isSameAsBuyer: Boolean = false,

    val selectedTax: Int? = null,

    val showTaxDialog: Boolean = false,

    // Sirf items ka total; additional charges isme nahi hain
    val subtotal: Double = 0.0,
    val tax: Double = 0.0,
    val isRoundOffEnabled: Boolean = false,
    val roundOffAmount: Double = 0.0,
    val total: Double = 0.0
) {
    /** GST isi par lagta hai: items + additional charges. */
    val taxableValue: Double get() = subtotal + charges.totalAmount()
}