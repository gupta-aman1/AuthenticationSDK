package com.example.jmd.features.profile.domain.model

data class Profile(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val bio: String,
    val profileImageUrl: String
)
