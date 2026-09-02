package com.example.jmd.di

import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.features.profile.data.local.dao.ProfileDao
import com.example.jmd.features.profile.data.remote.ProfileApi
import com.example.jmd.features.profile.data.repository.ProfileRepositoryImpl
import com.example.jmd.features.profile.domain.repository.ProfileRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ProfileModule {

    @Provides
    @Singleton
    fun provideProfileApi(client: HttpClient): ProfileApi {
        return ProfileApi(client)
    }

    @Provides
    @Singleton
    fun provideProfileDao(database: AppDatabase): ProfileDao {
        return database.profileDao()
    }

    @Provides
    @Singleton
    fun provideProfileRepository(
        api: ProfileApi,
        dao: ProfileDao
    ): ProfileRepository {
        return ProfileRepositoryImpl(api, dao)
    }
}
