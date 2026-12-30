package com.example.core.network

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    /** [message] is for the log; screens show their own translated text. */
    data class Error(val message: String, val isNetworkError: Boolean = false) : ApiResult<Nothing>()
    object Loading : ApiResult<Nothing>()
}