package com.example.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ApiWrapper(
    @SerialName("success") val success: Boolean,
    @SerialName("statusCode") val statusCode: Int,
    @SerialName("message") val message: String,
    @SerialName("data") val data: JsonElement? = null
)
