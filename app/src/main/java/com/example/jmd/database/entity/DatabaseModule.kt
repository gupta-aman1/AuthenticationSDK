package com.example.jmd.database.entity

import android.content.Context
import androidx.room.Room
import com.example.jmd.features.invoice.data.local.dao.InvoiceDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import jakarta.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {

        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "invoice_db"
        ).addMigrations(MIGRATION_7_8).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideInvoiceDao(db: AppDatabase): InvoiceDao {
        return db.invoiceDao()
    }
}