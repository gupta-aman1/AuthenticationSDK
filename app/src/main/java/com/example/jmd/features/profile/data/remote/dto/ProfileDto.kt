package com.example.jmd.features.profile.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val bio: String,
    val imageUrl: String
)
