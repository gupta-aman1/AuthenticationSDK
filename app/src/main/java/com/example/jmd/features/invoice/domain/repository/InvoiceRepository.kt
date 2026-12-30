package com.example.jmd.features.invoice.domain.repository

import com.example.core.network.ApiResult
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.model.InvoiceNumberSuggestion
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import kotlinx.coroutines.flow.Flow

interface InvoiceRepository {

    companion object {
        /** Save error when another invoice already has this number; nothing was saved. */
        const val DUPLICATE_INVOICE_NUMBER = "Invoice number already used"
    }

    /** Only reads: a number is taken when an invoice is saved, not when it is suggested. */
    suspend fun suggestInvoiceNumber(): InvoiceNumberSuggestion

    suspend fun createInvoice(state: InvoiceFormState): ApiResult<String>

    suspend fun updateInvoice(invoiceId: Int, state: InvoiceFormState): ApiResult<String>

    suspend fun getInvoiceById(invoiceId: Int): InvoiceWithFullData?

    suspend fun getLatestInvoice(): InvoiceWithFullData?

    suspend fun searchCustomersByGstin(query: String): List<CustomerSuggestion>

    suspend fun searchCustomersByName(name: String): List<CustomerSuggestion>

    /** Invoice numbers already raised against this PO. */
    suspend fun getInvoiceNumbersByPo(poNumber: String): List<String>

    fun getInvoices(): Flow<List<Invoice>>

    fun getInvoiceByNumber(invoiceNumber: String): Flow<InvoiceWithFullData?>
}