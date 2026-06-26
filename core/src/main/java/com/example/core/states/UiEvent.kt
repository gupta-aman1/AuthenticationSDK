package com.example.core.states

sealed class UiEvent {
    data class ShowError(val message: String) : UiEvent()
    data class ShowSuccess(val message: String) : UiEvent()
    object NavigateDashboard : UiEvent()
    data class NavigateToPreview(val invoiceId: String) : UiEvent()
}
