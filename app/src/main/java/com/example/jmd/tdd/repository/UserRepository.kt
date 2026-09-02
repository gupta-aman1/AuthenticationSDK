package com.example.jmd.tdd.repository

import com.example.jmd.tdd.ApiService

class UserRepository(
    private val api: ApiService
) {
    suspend fun getUsers(): List<String> {
        return api.getUsers()
    }
}