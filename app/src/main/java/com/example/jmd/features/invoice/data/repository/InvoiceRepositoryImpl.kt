package com.example.jmd.features.invoice.data.repository

import com.example.core.network.ApiResult
import com.example.core.network.NetworkExecutor
import com.example.jmd.features.invoice.data.local.dao.InvoiceDao
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper.toDomain
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper.toEntity
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper.toSuggestion
import com.example.jmd.features.invoice.data.remote.InvoiceApi
import com.example.jmd.features.invoice.domain.repository.InvoiceNumberGenerator
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.model.InvoiceNumberSuggestion
import com.example.jmd.features.invoice.domain.repository.model.InvoiceTax
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.utils.DateFormatter
import com.example.jmd.utils.JsonParser
import jakarta.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class InvoiceRepositoryImpl @Inject constructor(
    private val executor: NetworkExecutor,
    private val api: InvoiceApi,
    private val dao: InvoiceDao,
    private val parser: JsonParser
) : InvoiceRepository {

    override suspend fun suggestInvoiceNumber(): InvoiceNumberSuggestion {

        val financialYearStart = DateFormatter.getCurrentFinancialYearStart()
        val previous = dao.getLatestInvoiceNumber()

        var next = InvoiceNumberGenerator.next(previous, financialYearStart)

        // Latest number user ne khud chhota rakha ho to agla number pehle se
        // kisi purane bill ka ho sakta hai
        while (dao.countInvoicesWithNumber(next.trim()) > 0) {
            next = InvoiceNumberGenerator.next(next, financialYearStart)
        }

        return InvoiceNumberSuggestion(previous, next)
    }

    override suspend fun createInvoice(
        state: InvoiceFormState
    ): ApiResult<String> {

        // ✅ FULL FORM SAVE

        try {

                val customer = state.customer.toEntity()
                val consignee = state.customer.consigneeState.toEntity()
                val taxType = InvoiceTax.typeFor(customer.stateId)

                val invoice = InvoiceEntity(
                    invoiceNumber = state.order.invoiceNumber.trim(),
                    invoiceDate = state.order.invoiceDate,
                    challanNumber = state.order.challanNumber.trim(),
                    challanDate = state.order.challanDate,
                    poNumber = state.order.poNumber,
                    poDate = state.order.poDate,
                    transportation = state.order.transportation,
                    weightApprox = state.order.weightApprox,
                    customerId = 0,
                    consigneeId = 0,
                    selectedTax = state.selectedTax ?: 0,
                    subtotal = state.subtotal,
                    tax = state.tax,
                    taxType = taxType,
                    isRoundOffEnabled = state.isRoundOffEnabled,
                    roundOffAmount = state.roundOffAmount,
                    total = state.total
                )

              val id = dao.insertFullInvoice(
                    customer,
                    consignee,
                    invoice,
                    state.items,
                    state.charges
                )

           return ApiResult.Success(id)

        }
        catch (e: Exception){
            return ApiResult.Error(e.message ?: "Unknown Error")
        }
    }

    /**
     * Edit save: naya row banane ke bajaye invoice ke apne customer/consignee
     * rows hi update hote hain, taaki invoice ki id aur uske linked rows same
     * rahein aur list me duplicate bill na aaye.
     */
    override suspend fun updateInvoice(
        invoiceId: Int,
        state: InvoiceFormState
    ): ApiResult<String> {

        return try {

            val existing = dao.getInvoiceById(invoiceId)
                ?: return ApiResult.Error("Invoice not found")

            val customerId = existing.customer?.id
            val consigneeId = existing.consignee?.id

            if (customerId == null || consigneeId == null) {
                return ApiResult.Error("Invoice data is incomplete")
            }

            val customer = state.customer.toEntity().copy(id = customerId)
            val consignee = state.customer.consigneeState.toEntity().copy(id = consigneeId)

            val invoice = existing.invoice.copy(
                invoiceNumber = state.order.invoiceNumber,
                invoiceDate = state.order.invoiceDate,
                challanNumber = state.order.challanNumber,
                challanDate = state.order.challanDate,
                poNumber = state.order.poNumber,
                poDate = state.order.poDate,
                transportation = state.order.transportation,
                weightApprox = state.order.weightApprox,
                selectedTax = state.selectedTax ?: 0,
                subtotal = state.subtotal,
                tax = state.tax,
                taxType = InvoiceTax.typeFor(customer.stateId),
                isRoundOffEnabled = state.isRoundOffEnabled,
                roundOffAmount = state.roundOffAmount,
                total = state.total
            )

            val id = dao.updateFullInvoice(
                customer,
                consignee,
                invoice,
                state.items,
                state.charges
            )

            ApiResult.Success(id)

        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Unknown Error")
        }
    }

    override suspend fun getInvoiceById(invoiceId: Int): InvoiceWithFullData? {
        return dao.getInvoiceById(invoiceId)
    }

    override suspend fun getLatestInvoice(): InvoiceWithFullData? {
        return dao.getLatestInvoice().firstOrNull()
    }

    override suspend fun searchCustomersByGstin(
        query: String
    ): List<CustomerSuggestion> {

        return dao.searchCustomersByGstin(query).map { it.toSuggestion() }
    }

    override suspend fun searchCustomersByName(name: String): List<CustomerSuggestion> {
        return dao.searchCustomersByName(name.trim()).map { it.toSuggestion() }
    }

    override suspend fun getInvoiceNumbersByPo(poNumber: String): List<String> {
        return dao.getInvoiceNumbersByPo(poNumber.trim())
    }



        override fun getInvoices(): Flow<List<Invoice>> {
            return dao.getAllInvoices().map { entityList ->
                entityList.map { it.toDomain() }
            }
        }

    override fun getInvoiceByNumber(invoiceNumber: String): Flow<InvoiceWithFullData?> {

        return dao.getInvoiceByInvoiceNumber(invoiceNumber).map { it.firstOrNull() }
    }


}