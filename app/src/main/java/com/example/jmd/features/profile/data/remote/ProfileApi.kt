package com.example.jmd.features.profile.data.remote

import com.example.core.network.ApiEndpoints
import com.example.jmd.features.profile.data.remote.dto.ProfileDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import jakarta.inject.Inject

class ProfileApi @Inject constructor(
    private val client: HttpClient
) {
    suspend fun getProfile(): ProfileDto {
        return client.get(ApiEndpoints.PROFILE).body()
    }
}
