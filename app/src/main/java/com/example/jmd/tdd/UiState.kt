package com.example.jmd.tdd

sealed class UiState {

    object Loading: UiState()

    data class Success(val users: List<String>): UiState()

    data class Error(val message: String): UiState()
}