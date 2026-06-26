package com.example.authentication
import com.example.authentication.repository.LoginRepository
import com.example.core.datastore.SessionDataStore
import com.example.core.network.NetworkExecutor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    fun provideLoginRepository(
        executor: NetworkExecutor,
        sessionDataStore: SessionDataStore
    ): LoginRepository {
        return LoginRepository(
            executor = executor,
            session = sessionDataStore
        )
    }
}
