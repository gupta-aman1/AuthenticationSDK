package com.example.jmd.features.profile.data.mapper

import com.example.jmd.features.profile.data.local.entity.ProfileEntity
import com.example.jmd.features.profile.data.remote.dto.ProfileDto
import com.example.jmd.features.profile.domain.model.Profile

object ProfileMapper {
    fun ProfileDto.toEntity(): ProfileEntity {
        return ProfileEntity(
            id = id,
            name = name,
            email = email,
            phone = phone,
            bio = bio,
            profileImageUrl = imageUrl
        )
    }

    fun ProfileEntity.toDomain(): Profile {
        return Profile(
            id = id,
            name = name,
            email = email,
            phone = phone,
            bio = bio,
            profileImageUrl = profileImageUrl
        )
    }
}
