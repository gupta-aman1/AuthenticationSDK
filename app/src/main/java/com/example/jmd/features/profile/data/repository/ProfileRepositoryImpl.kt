package com.example.jmd.features.profile.data.repository

import com.example.core.network.ApiResult
import com.example.jmd.features.profile.data.local.dao.ProfileDao
import com.example.jmd.features.profile.data.mapper.ProfileMapper.toDomain
import com.example.jmd.features.profile.data.mapper.ProfileMapper.toEntity
import com.example.jmd.features.profile.data.remote.ProfileApi
import com.example.jmd.features.profile.domain.model.Profile
import com.example.jmd.features.profile.domain.repository.ProfileRepository
import jakarta.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class ProfileRepositoryImpl @Inject constructor(
    private val api: ProfileApi,
    private val dao: ProfileDao
) : ProfileRepository {

    override fun getProfile(): Flow<ApiResult<Profile>> {
        return dao.getProfile().map { entity ->
            if (entity != null) {
                ApiResult.Success(entity.toDomain())
            } else {
                ApiResult.Loading // Or a custom Empty state
            }
        }.onStart {
            emit(ApiResult.Loading)
            // Trigger a refresh automatically when observing starts
            refreshProfile()
        }
    }

    override suspend fun refreshProfile(): ApiResult<Unit> {
        return try {
            val profileDto = api.getProfile()
            dao.insertProfile(profileDto.toEntity())
            ApiResult.Success(Unit)
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Failed to refresh profile")
        }
    }
}
