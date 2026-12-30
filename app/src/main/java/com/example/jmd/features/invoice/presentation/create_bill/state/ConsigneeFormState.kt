package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.localization.UiText
import com.example.core.model.StateModel


data class ConsigneeFormState(
    val Consgineename: String = "",
    val Consgineephone: String = "",
    val Consigneeaddress: String = "",
    val ConsigneeGstin: String = "",
    val ConsigneeState: String = "",
    val Consigneestate: StateModel? = null,
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val gstinError: UiText? = null,
    val stateError: UiText? = null,
    val addressError: UiText? = null
) {
}