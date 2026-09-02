package com.example.jmd.features.profile.domain.usecase

import com.example.core.network.ApiResult
import com.example.jmd.features.profile.domain.model.Profile
import com.example.jmd.features.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import jakarta.inject.Inject

/**
 * Use Case to fetch the user profile.
 * Following SOLID principles, each use case has a single responsibility.
 */
class GetProfileUseCase @Inject constructor(
    private val repository: ProfileRepository
) {
    operator fun invoke(): Flow<ApiResult<Profile>> {
        return repository.getProfile()
    }
}
