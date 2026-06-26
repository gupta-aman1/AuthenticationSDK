package com.example.core.network

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType.Application.Json
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

suspend inline fun <reified T> unwrapResponse(
    response: HttpResponse
): NetworkResult<T> {

    return try {
        val wrapper = response.body<ApiWrapper>()

        if (!wrapper.success || wrapper.data == null) {
            return NetworkResult.Error(
                wrapper.statusCode.toString(),
                wrapper.message
            )
        }

        val json = Json { ignoreUnknownKeys = true }

        val parsed: T = when (wrapper.data) {
            is JsonObject ->
                json.decodeFromJsonElement(wrapper.data)

            is JsonArray ->
                json.decodeFromJsonElement(wrapper.data)

            else ->
                return NetworkResult.Error(
                    wrapper.statusCode.toString(),
                    "Invalid data format"
                )
        }

        NetworkResult.Success(parsed)

    } catch (e: IOException) {
        NetworkResult.NetworkError("No internet connection")
    } catch (e: Exception) {
        NetworkResult.Error("UNKNOWN", "Something went wrong")
    }
}
