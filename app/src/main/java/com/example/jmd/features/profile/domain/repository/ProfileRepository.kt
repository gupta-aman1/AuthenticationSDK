package com.example.jmd.features.profile.domain.repository

import com.example.core.network.ApiResult
import com.example.jmd.features.profile.domain.model.Profile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun getProfile(): Flow<ApiResult<Profile>>
    suspend fun refreshProfile(): ApiResult<Unit>
}
