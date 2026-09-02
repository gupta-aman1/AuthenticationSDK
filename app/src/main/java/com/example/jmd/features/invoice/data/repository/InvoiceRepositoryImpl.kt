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
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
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

    override suspend fun createInvoice(
        state: InvoiceFormState
    ): ApiResult<String> {

        // ✅ FULL FORM SAVE

        try {

                val customer = state.customer.toEntity()
                val consignee = state.customer.consigneeState.toEntity()
                var taxType: String= "NONE"
                if(customer.stateId == "09")
                {
                    taxType= "CGST_SGST"
                }
                else
                {
                    taxType = "IGST"
                }

                val invoice = InvoiceEntity(
                    invoiceNumber = state.order.invoiceNumber,
                    invoiceDate = state.order.invoiceDate,
                    challanNumber = state.order.challanNumber,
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
                    state.items
                )

           return ApiResult.Success(id)

        }
        catch (e: Exception){
            ApiResult.Error(e.message ?: "Unknown Error")
        }



        return ApiResult.Error("TEST ROOM DB "?: "Unknown Error")
    }

    override suspend fun getLatestInvoice(): InvoiceWithFullData? {
        return dao.getLatestInvoice().firstOrNull()
    }

    override suspend fun searchCustomersByGstin(
        query: String
    ): List<CustomerSuggestion> {

        return dao.searchCustomersByGstin(query).map { it.toSuggestion() }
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