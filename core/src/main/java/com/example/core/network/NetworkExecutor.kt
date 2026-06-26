package com.example.core.network

import io.ktor.client.statement.HttpResponse

interface NetworkExecutor {
    suspend fun execute(
        call: suspend () -> HttpResponse
    ): HttpResponse
}
