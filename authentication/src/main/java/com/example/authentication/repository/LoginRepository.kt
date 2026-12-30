package com.example.authentication.repository

import com.example.authentication.model.LoginRequest
import com.example.authentication.model.LoginResponse
import com.example.core.datastore.SessionDataStore
import com.example.core.network.ApiEndpoints
import com.example.core.network.ApiResult
import com.example.core.network.KtorClient
import com.example.core.network.NetworkExecutor
import com.example.core.network.NetworkResult
import com.example.core.network.unwrapResponse
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import jakarta.inject.Inject
import java.io.IOException

class LoginRepository @Inject constructor(
    private val executor: NetworkExecutor,
    private val session: SessionDataStore
) {

    val token = session.token

    val isLoggedIn = session.isLoggedIn
    suspend fun login(request: LoginRequest): ApiResult<Unit> {

        val response = try {
            executor.execute {
                KtorClient.client.post(ApiEndpoints.LOGIN) {
                    setBody(request)
                }
            }
        } catch (e: IOException) {
            return ApiResult.Error(e.toString(), isNetworkError = true)
        }
        return when (val result = unwrapResponse<LoginResponse>(response)) {

            is NetworkResult.Success -> {
                session.saveSession(result.data.token)
                ApiResult.Success(Unit)
            }

            is NetworkResult.Error ->
                ApiResult.Error(result.message)

            is NetworkResult.NetworkError ->
                ApiResult.Error(result.message, isNetworkError = true)
        }
    }
}