package com.example.jmd.features.invoice.presentation.create_bill.state

import com.example.core.localization.UiText

/** Charge jo abhi bhara ja raha hai, list me judne se pehle. */
data class ChargeFormState(
    val type: String? = null,
    val amount: String = "",

    // null = add mode, warna us index ka charge edit ho raha hai
    val editingIndex: Int? = null,

    // validation fields
    val typeError: UiText? = null,
    val amountError: UiText? = null
) {
    val isEditing get() = editingIndex != null

    /** Add/Update nahi dabaya gaya, isliye total me abhi shaamil nahi. */
    val isPending get() = isEditing || amount.isNotBlank()
}
