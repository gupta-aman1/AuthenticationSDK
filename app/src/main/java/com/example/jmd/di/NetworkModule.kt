package com.example.jmd.di

import com.example.core.network.KtorClient
import com.example.core.network.KtorNetworkExecutor
import com.example.core.network.NetworkExecutor

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import jakarta.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient =
        KtorClient.client

    @Provides
    @Singleton
    fun provideNetworkExecutor(
        client: HttpClient
    ): NetworkExecutor =
        KtorNetworkExecutor(client)
}
