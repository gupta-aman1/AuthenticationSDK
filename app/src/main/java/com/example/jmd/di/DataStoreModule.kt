package com.example.jmd.di
import android.content.Context
import com.example.core.datastore.LanguageDataStore
import com.example.core.datastore.SessionDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import jakarta.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    @Provides
    @Singleton
    fun provideSessionDataStore(
        @ApplicationContext context: Context
    ): SessionDataStore =
        SessionDataStore(context)

    @Provides
    @Singleton
    fun provideLanguageDataStore(
        @ApplicationContext context: Context
    ): LanguageDataStore =
        LanguageDataStore(context)
}
