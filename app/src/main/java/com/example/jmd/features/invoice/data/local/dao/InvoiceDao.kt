package com.example.jmd.features.invoice.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper.toEntity

import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharges(charges: List<InvoiceChargeEntity>)

    @Transaction
    suspend fun insertFullInvoice(
        customer: CustomerEntity,
        consignee: ConsigneeEntity,
        invoice: InvoiceEntity,
        items: List<InvoiceItem>,
        charges: List<AdditionalCharge>
    ) : String {

        requireUnusedInvoiceNumber(invoice)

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
        insertCharges(charges.map { it.toEntity(invoiceId) })
        return invoiceId.toString()
    }

    /**
     * Save ke transaction ke andar hi chalta hai. Room ek time par ek hi write
     * transaction chalata hai, isliye check aur insert ke beech koi dusra
     * save same number nahi le sakta.
     */
    suspend fun requireUnusedInvoiceNumber(invoice: InvoiceEntity) {

        if (invoice.invoiceNumber.isBlank()) return

        check(countInvoicesWithNumber(invoice.invoiceNumber.trim(), invoice.id) == 0) {
            InvoiceRepository.DUPLICATE_INVOICE_NUMBER
        }
    }

    @Query("""
    SELECT COUNT(*) FROM invoice
    WHERE TRIM(invoiceNumber) = :invoiceNumber COLLATE NOCASE AND id != :exceptId
""")
    suspend fun countInvoicesWithNumber(invoiceNumber: String, exceptId: Int = 0): Int

    @Query("SELECT invoiceNumber FROM invoice WHERE id = :invoiceId")
    suspend fun getInvoiceNumber(invoiceId: Int): String?

    /** Sabse naya saved number; bina number wale purane bills chhod kar. */
    @Query("SELECT invoiceNumber FROM invoice WHERE TRIM(invoiceNumber) != '' ORDER BY id DESC LIMIT 1")
    suspend fun getLatestInvoiceNumber(): String?

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Update
    suspend fun updateConsignee(consignee: ConsigneeEntity)

    @Update
    suspend fun updateInvoice(invoice: InvoiceEntity)

    @Query("DELETE FROM invoice_item WHERE invoiceId = :invoiceId")
    suspend fun deleteItemsByInvoiceId(invoiceId: Int)

    @Query("DELETE FROM invoice_charge WHERE invoiceId = :invoiceId")
    suspend fun deleteChargesByInvoiceId(invoiceId: Int)

    /**
     * Edit flow: customer/consignee rows ko usi jagah update karte hain
     * (har invoice ka apna row hota hai, isliye dusre bill affect nahi hote)
     * aur items/charges ko delete karke fresh insert karte hain — kyunki user item
     * add/remove dono kar sakta hai.
     */
    @Transaction
    suspend fun updateFullInvoice(
        customer: CustomerEntity,
        consignee: ConsigneeEntity,
        invoice: InvoiceEntity,
        items: List<InvoiceItem>,
        charges: List<AdditionalCharge>
    ): String {

        // Number badla hi nahi to check nahi: purane duplicate bills bhi edit ho sakein
        if (getInvoiceNumber(invoice.id) != invoice.invoiceNumber) {
            requireUnusedInvoiceNumber(invoice)
        }

        updateCustomer(customer)
        updateConsignee(consignee)
        updateInvoice(invoice)

        deleteItemsByInvoiceId(invoice.id)
        insertItems(items.map { it.toEntity(invoice.id) })

        deleteChargesByInvoiceId(invoice.id)
        insertCharges(charges.map { it.toEntity(invoice.id) })

        return invoice.id.toString()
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

    /** PO scan: GSTIN na mile to naam se purana customer dhoondhne ke liye. */
    @Query("""
    SELECT * FROM customer
    WHERE id IN (
        SELECT MAX(id) FROM customer
        WHERE TRIM(name) = :name COLLATE NOCASE
        GROUP BY gstin, name, address, phone, stateId, stateName
    )
    ORDER BY id DESC
    LIMIT 10
""")
    suspend fun searchCustomersByName(name: String): List<CustomerEntity>

    @Query("SELECT invoiceNumber FROM invoice WHERE TRIM(poNumber) = :poNumber COLLATE NOCASE ORDER BY id")
    suspend fun getInvoiceNumbersByPo(poNumber: String): List<String>

    @Transaction
    @Query("SELECT * FROM invoice WHERE invoiceNumber = :invoiceNumber")
    fun getInvoiceByInvoiceNumber(invoiceNumber: String): Flow<List<InvoiceWithFullData>>

    /** Edit screen ko form prefill karne ke liye ek hi baar poora data chahiye. */
    @Transaction
    @Query("SELECT * FROM invoice WHERE id = :invoiceId")
    suspend fun getInvoiceById(invoiceId: Int): InvoiceWithFullData?



}