package com.example.authentication.presentation

import android.util.Log
import androidx.compose.runtime.mutableStateOf

import com.example.authentication.R
import com.example.authentication.model.LoginRequest
import com.example.authentication.repository.LoginRepository
import com.example.core.base.BaseViewModel
import com.example.core.localization.UiText
import com.example.core.network.ApiResult
import com.example.core.states.UiEvent
import com.example.core.states.UiState

import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow


@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: LoginRepository
) : BaseViewModel() {

    private val _state = mutableStateOf(UiState<Unit>())
    val state get() = _state

    private val _token = mutableStateOf("")
    val token get() = _token
    private val _event = MutableSharedFlow<UiEvent>()
    val event = _event.asSharedFlow()

    private companion object {
        const val TAG = "LoginViewModel"
    }

    fun login(email: String, password: String) {

        // ✅ BUSINESS VALIDATION
        if (email.isBlank() || password.isBlank()) {
            _state.value = UiState(error = UiText(R.string.login_error_empty))
            return
        }

        // ✅ SINGLE coroutine entry point
        launchSafe(
            onError = { message ->
                Log.e(TAG, "Login failed: $message")
                _state.value = UiState(error = UiText(R.string.login_error_unexpected))
            }
        ) {
            _state.value = UiState(isLoading = true)

            when (val result = repository.login(LoginRequest(email, password))) {
                is ApiResult.Success<Unit> -> {
                    _token.value = repository.token.toString()
                    _state.value = UiState(data = Unit)
                    _event.emit(UiEvent.NavigateDashboard)
                }

                is ApiResult.Error -> {
                    Log.e(TAG, "Login failed: ${result.message}")
                    _state.value = UiState(
                        error = UiText(
                            if (result.isNetworkError) R.string.login_error_network else R.string.login_error_failed
                        )
                    )
                }
                else->
                {

                }
            }
        }
    }
}

