package com.example.core.base

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

abstract class BaseViewModel : ViewModel() {

    /** @param onError receives the technical reason, which is for the log and not for the user */
    protected fun launchSafe(
        onError: (String) -> Unit = {},
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                onError(e.message ?: "Unexpected error")
            }
        }
    }
}

