package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.localization.UiText
import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion


data class CustomerFormState(
    val name: String="",
    val phone: String="",
    val address: String="",
    val gstin: String="",
    val state: StateModel? = null,
    val isSameAsBuyer: Boolean = false,
    val consigneeState: ConsigneeFormState = ConsigneeFormState(),

    // GSTIN type karte hi DB se aane wale purane customers
    val gstinSuggestions: List<CustomerSuggestion> = emptyList(),

    // 🔥 validation fields
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val stateError: UiText? = null,
    val gstinError: UiText? = null,
    val addressError: UiText? = null
)