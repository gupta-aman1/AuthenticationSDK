package com.example.jmd.tdd.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jmd.tdd.repository.UserRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class UserViewModel(
    private val repository: UserRepository
) : ViewModel() {

    val users = MutableStateFlow<List<String>>(emptyList())

    fun loadUsers() {
        viewModelScope.launch {

            users.value = repository.getUsers()


        }
    }
}