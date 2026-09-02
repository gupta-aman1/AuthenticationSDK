package com.example.jmd.features.invoice.domain.repository.usecases

import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import jakarta.inject.Inject
import kotlinx.coroutines.flow.Flow

class GetInvoicesUseCase @Inject constructor(
    private val repository: InvoiceRepository
) {
    operator fun invoke(): Flow<List<Invoice>> {
        return repository.getInvoices()
    }

    // Other related actions
    fun getInvoiceByNumber(invoiceNumber: String): Flow<InvoiceWithFullData?> {
        return repository.getInvoiceByNumber(invoiceNumber)
    }
}
