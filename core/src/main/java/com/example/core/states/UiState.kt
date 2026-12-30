package com.example.core.states

import com.example.core.localization.UiText

data class UiState<T>(
    val isLoading: Boolean = false,
    val data: T? = null,
    val error: UiText? = null
)
