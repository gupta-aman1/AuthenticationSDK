package com.example.core.states

import com.example.core.localization.UiText

sealed class UiEvent {
    data class ShowError(val message: UiText) : UiEvent()
    data class ShowSuccess(val message: UiText) : UiEvent()
    object NavigateDashboard : UiEvent()
    data class NavigateToPreview(val invoiceId: String) : UiEvent()
}
