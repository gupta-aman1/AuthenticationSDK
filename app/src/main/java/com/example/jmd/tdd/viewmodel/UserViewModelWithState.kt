package com.example.jmd.tdd.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jmd.tdd.UiState
import com.example.jmd.tdd.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class UserViewModelWithState(
    private val repository: UserRepository
) : ViewModel() {

   // val users = MutableStateFlow<List<String>>(emptyList())

    val state =MutableStateFlow<UiState>(UiState.Loading)

    fun loadUsers() {
        viewModelScope.launch {

                try {
                    val users = repository.getUsers()

                    state.value = UiState.Success(users)
                }
                catch (e: Exception)
                {
                    state.value = UiState.Error("Something went wrong")
                }
        }
    }
}