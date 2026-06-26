package com.example.jmd.di

import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class InvoiceModule {
    @Binds
    abstract fun bindInvoiceRepository(
        impl: InvoiceRepositoryImpl
    ): InvoiceRepository
}