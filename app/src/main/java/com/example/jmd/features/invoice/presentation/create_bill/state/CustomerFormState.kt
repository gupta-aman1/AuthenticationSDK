package com.example.jmd.features.invoice.presentation.create_bill.state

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
    val nameError: String? = null,
    val phoneError: String? = null,
    val stateError: String? = null,
    val gstinError: String? = null,
    val addressError: String? = null
)