package com.example.jmd.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PoLookupTest {

    private lateinit var database: AppDatabase
    private val dao get() = database.invoiceDao()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = database.close()

    private suspend fun save(invoiceNumber: String, poNumber: String) = dao.insertFullInvoice(
        CustomerEntity(name = "North Central Railway", phone = "", address = "Kanpur", gstin = "", stateId = "09", stateName = "Uttar Pradesh"),
        ConsigneeEntity(name = "OS/MEMU/CNB", phone = "", address = "", gstin = "", stateId = "", stateName = ""),
        InvoiceEntity(
            invoiceNumber = invoiceNumber, invoiceDate = "1/7/2025", challanNumber = "", challanDate = "",
            poNumber = poNumber, poDate = "19/6/2025", transportation = "", weightApprox = "",
            customerId = 0, consigneeId = 0, selectedTax = 18, subtotal = 100.0, tax = 18.0,
            taxType = "CGST_SGST", total = 118.0
        ),
        emptyList(),
        emptyList()
    )

    @Test
    fun `invoices for a PO are found despite case and spaces`() = runTest {
        save("INV-1", "AF/118 ")
        save("INV-2", "af/118")
        save("INV-3", "AF/119")

        assertThat(dao.getInvoiceNumbersByPo("AF/118")).containsExactly("INV-1", "INV-2").inOrder()
    }

    @Test
    fun `a repeat customer is suggested once by name`() = runTest {
        save("INV-1", "A")
        save("INV-2", "B")

        assertThat(dao.searchCustomersByName("NORTH CENTRAL RAILWAY")).hasSize(1)
        assertThat(dao.searchCustomersByName("Railway")).isEmpty()
    }
}
