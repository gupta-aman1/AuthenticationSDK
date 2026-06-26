package com.example.core.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import jakarta.inject.Inject
import kotlinx.io.IOException

class KtorNetworkExecutor @Inject constructor(
    private val client: HttpClient
) : NetworkExecutor {

    override suspend fun execute(
        call: suspend () -> HttpResponse
    ): HttpResponse = call()
}

