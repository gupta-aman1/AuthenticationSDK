package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.model.StateModel


data class ConsigneeFormState(
    val Consgineename: String = "",
    val Consgineephone: String = "",
    val Consigneeaddress: String = "",
    val ConsigneeGstin: String = "",
    val ConsigneeState: String = "",
    val Consigneestate: StateModel? = null,
    val nameError: String? = null,
    val phoneError: String? = null,
    val gstinError: String? = null,
    val stateError: String? = null,
    val addressError: String? = null
) {
}