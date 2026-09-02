package com.example.jmd.features.profile.domain.usecase

import com.example.core.network.ApiResult
import com.example.jmd.features.profile.domain.repository.ProfileRepository
import jakarta.inject.Inject

class RefreshProfileUseCase @Inject constructor(
    private val repository: ProfileRepository
) {
    suspend operator fun invoke(): ApiResult<Unit> {
        return repository.refreshProfile()
    }
}
