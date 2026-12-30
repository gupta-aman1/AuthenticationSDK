package com.example.jmd.doubles

import com.example.core.network.ApiResult
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.model.InvoiceNumberSuggestion
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeInvoiceRepository(
    private val suggestions: List<CustomerSuggestion> = emptyList()
) : InvoiceRepository {

    override suspend fun suggestInvoiceNumber() =
        InvoiceNumberSuggestion(previous = null, next = "INV-001")

    override suspend fun createInvoice(state: InvoiceFormState): ApiResult<String> =
        ApiResult.Success("1")

    override suspend fun updateInvoice(
        invoiceId: Int,
        state: InvoiceFormState
    ): ApiResult<String> = ApiResult.Success(invoiceId.toString())

    override suspend fun getInvoiceById(invoiceId: Int): InvoiceWithFullData? = null

    override suspend fun getLatestInvoice(): InvoiceWithFullData? = null

    override suspend fun searchCustomersByGstin(
        query: String
    ): List<CustomerSuggestion> = suggestions.filter { it.gstin.startsWith(query) }

    override suspend fun searchCustomersByName(name: String): List<CustomerSuggestion> =
        suggestions.filter { it.name.equals(name, ignoreCase = true) }

    override suspend fun getInvoiceNumbersByPo(poNumber: String): List<String> = emptyList()

    override fun getInvoices(): Flow<List<Invoice>> = flowOf(emptyList())

    override fun getInvoiceByNumber(
        invoiceNumber: String
    ): Flow<InvoiceWithFullData?> = flowOf(null)
}
