package com.example.authentication.presentation

import androidx.compose.runtime.mutableStateOf

import com.example.authentication.model.LoginRequest
import com.example.authentication.repository.LoginRepository
import com.example.core.base.BaseViewModel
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

    fun login(email: String, password: String) {

        // ✅ BUSINESS VALIDATION
        if (email.isBlank() || password.isBlank()) {
            _state.value = UiState(error = "Email and password cannot be empty")
            return
        }

        // ✅ SINGLE coroutine entry point
        launchSafe(
            onError = { message ->
                _state.value = UiState(error = message)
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
                    _state.value = UiState(error = result.message)
                }
                else->
                {

                }
            }
        }
    }
}

