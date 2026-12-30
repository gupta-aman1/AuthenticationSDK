package com.example.jmd.features.poscan.location

import io.ktor.client.HttpClient
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import jakarta.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

@Serializable
data class PostOffice(
    @SerialName("Name") val name: String? = null,
    @SerialName("Block") val block: String? = null,
    @SerialName("District") val district: String? = null,
    @SerialName("Division") val division: String? = null,
    @SerialName("Region") val region: String? = null,
    @SerialName("State") val state: String? = null,
    @SerialName("Country") val country: String? = null,
    @SerialName("Pincode") val pinCode: String? = null
)

@Serializable
private data class PinCodeReply(
    @SerialName("Status") val status: String,
    @SerialName("PostOffice") val postOffices: List<PostOffice>? = null
)

/** India Post's PIN code search. Free, no key; only the PIN code is sent. */
class PostalPinApi @Inject constructor(client: HttpClient) {

    // The shared client logs whole requests, and the PIN code comes from the customer's PO.
    private val client = client.config { install(Logging) { level = LogLevel.NONE } }

    /**
     * Empty when the PIN code does not exist, which the service reports as HTTP 200 with Status "Error".
     * @throws IOException when offline or when the server gives no usable answer
     */
    suspend fun postOffices(pinCode: String): List<PostOffice> {

        repeat(ATTEMPTS) { attempt ->

            val response = client.get("$URL/$pinCode")

            if (response.status.isSuccess()) {
                val reply = JSON.decodeFromString<List<PinCodeReply>>(response.bodyAsText()).firstOrNull()
                return reply?.takeIf { it.status == "Success" }?.postOffices.orEmpty()
            }

            // Only a passing server problem is worth one more try; a rate limit is not.
            if (response.status.value < 500) throw IOException("HTTP ${response.status.value}")

            if (attempt < ATTEMPTS - 1) delay(RETRY_DELAY_MS)
        }

        throw IOException("Server error")
    }

    private companion object {
        const val URL = "https://api.postalpincode.in/pincode"
        const val ATTEMPTS = 2
        const val RETRY_DELAY_MS = 1_000L
        val JSON = Json { ignoreUnknownKeys = true }
    }
}
