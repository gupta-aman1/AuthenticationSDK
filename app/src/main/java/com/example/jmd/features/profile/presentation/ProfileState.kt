package com.example.jmd.features.profile.presentation

import com.example.jmd.features.profile.domain.model.Profile

data class ProfileState(
    val isLoading: Boolean = false,
    val profile: Profile? = null,
    val error: String? = null
)
