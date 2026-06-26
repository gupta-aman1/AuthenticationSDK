package com.example.jmd.features.invoice.data.remote

import android.util.Log
import com.example.core.network.ApiEndpoints
import com.example.jmd.features.invoice.domain.repository.model.InvoiceRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import jakarta.inject.Inject

class InvoiceApi @Inject constructor(
    private val client: HttpClient
) {

    suspend fun createInvoice(request: InvoiceRequest): HttpResponse {

        return client.post(ApiEndpoints.Invoice_Create) {
            contentType(ContentType.Application.Json)
            setBody(request)

            Log.d("REQ ",request.toString())
        }
    }




    val printLength: String.() -> Unit = {
        println(length)
    }

    val sum ={ a:Int, b:Int -> a + b }
}