package com.example.jmd.features.invoice.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper.toEntity

import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import kotlinx.coroutines.flow.Flow

@Dao
interface InvoiceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsignee(consignee: ConsigneeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<InvoiceItemEntity>)

    @Transaction
    suspend fun insertFullInvoice(
        customer: CustomerEntity,
        consignee: ConsigneeEntity,
        invoice: InvoiceEntity,
        items: List<InvoiceItem>
    ) : String {

        val customerId = insertCustomer(customer).toInt()
        val consigneeId = insertConsignee(consignee).toInt()

        val invoiceId = insertInvoice(
            invoice.copy(
                customerId = customerId,
                consigneeId = consigneeId
            )
        ).toInt()

        val itemEntities = items.map { it.toEntity(invoiceId) }

        insertItems(itemEntities)
        return invoiceId.toString()
    }

    @Transaction
    @Query("SELECT * FROM invoice")
    suspend fun getInvoices(): List<InvoiceWithFullData>

    @Transaction
    @Query("""
    SELECT * FROM invoice 
    ORDER BY id DESC 
    LIMIT 1
""")
    suspend fun getLatestInvoice(): List<InvoiceWithFullData>



    @Query("SELECT * FROM invoice ORDER BY id DESC")
    fun getAllInvoices(): Flow<List<InvoiceEntity>>

    /**
     * Matching GSTIN ke saare customers, taaki user khud choose kar sake.
     * Har invoice ek naya customer row banata hai, isliye bilkul ek jaise
     * records (same name/address/phone/state) ko ek hi entry me collapse
     * kiya jata hai — warna same customer 20 baar list me aayega.
     */
    @Query("""
    SELECT * FROM customer
    WHERE id IN (
        SELECT MAX(id) FROM customer
        WHERE gstin LIKE :query || '%'
        GROUP BY gstin, name, address, phone, stateId, stateName
    )
    ORDER BY id DESC
    LIMIT 25
""")
    suspend fun searchCustomersByGstin(query: String): List<CustomerEntity>

    @Transaction
    @Query("SELECT * FROM invoice WHERE invoiceNumber = :invoiceNumber")
    fun getInvoiceByInvoiceNumber(invoiceNumber: String): Flow<List<InvoiceWithFullData>>



}