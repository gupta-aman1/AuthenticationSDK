package com.example.jmd.features.invoice

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.StateModel
import com.example.core.network.ApiResult
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.features.invoice.data.local.dao.InvoiceDao
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.utils.JsonParser
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InvoiceRepositoryImplTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: InvoiceDao
    private lateinit var repository: InvoiceRepositoryImpl

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        dao = database.invoiceDao()
        repository = repositoryWith(dao)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repositoryWith(dao: InvoiceDao) = InvoiceRepositoryImpl(
        executor = mockk(),
        api = mockk(),
        dao = dao,
        parser = JsonParser()
    )

    private fun item(name: String) = InvoiceItem(
        name = name,
        qty = 2.0,
        price = 50.0,
        unit = "NOS",
        hsn = "857"
    )

    private fun form(
        invoiceNumber: String = "INV-1",
        customerName: String = "RAM TRADERS",
        state: StateModel = StateModel("Uttar Pradesh", "09"),
        items: List<InvoiceItem> = listOf(item("PIPE"), item("ROD"))
    ) = InvoiceFormState(
        customer = CustomerFormState(
            name = customerName,
            state = state,
            consigneeState = ConsigneeFormState(Consgineename = "SHYAM STEEL")
        ),
        order = OrderFormState(invoiceNumber = invoiceNumber),
        items = items,
        selectedTax = 18,
        subtotal = 200.0,
        tax = 36.0,
        total = 236.0
    )

    private suspend fun createAndGetId(state: InvoiceFormState = form()): Int {
        val result = repository.createInvoice(state)
        assertTrue("Expected Success but was $result", result is ApiResult.Success)
        return (result as ApiResult.Success).data.toInt()
    }

    // ---------- CREATE ----------

    @Test
    fun `createInvoice saves the full invoice and returns its id`() = runTest {
        val id = createAndGetId()

        val saved = repository.getInvoiceById(id)

        assertNotNull(saved)
        assertEquals("INV-1", saved!!.invoice.invoiceNumber)
        assertEquals(236.0, saved.invoice.total, 0.0)
        assertEquals("CGST_SGST", saved.invoice.taxType)
        assertEquals("RAM TRADERS", saved.customer?.name)
        assertEquals("SHYAM STEEL", saved.consignee?.name)
        assertEquals(listOf("PIPE", "ROD"), saved.items.map { it.name })
    }

    @Test
    fun `createInvoice returns the real error when saving fails`() = runTest {
        val failingDao = mockk<InvoiceDao>()
        coEvery {
            failingDao.insertFullInvoice(any(), any(), any(), any(), any())
        } throws IllegalStateException("disk full")

        val result = repositoryWith(failingDao).createInvoice(form())

        assertEquals(ApiResult.Error("disk full"), result)
    }

    @Test
    fun `createInvoice falls back to Unknown Error when the exception has no message`() = runTest {
        val failingDao = mockk<InvoiceDao>()
        coEvery {
            failingDao.insertFullInvoice(any(), any(), any(), any(), any())
        } throws IllegalStateException()

        val result = repositoryWith(failingDao).createInvoice(form())

        assertEquals(ApiResult.Error("Unknown Error"), result)
    }

    // ---------- UPDATE ----------

    @Test
    fun `updateInvoice changes the same invoice and replaces its items`() = runTest {
        val id = createAndGetId()
        val before = repository.getInvoiceById(id)!!

        val result = repository.updateInvoice(
            id,
            form(
                invoiceNumber = "INV-1-EDITED",
                customerName = "MOHAN TRADERS",
                state = StateModel("Maharashtra", "27"),
                items = listOf(item("SHEET"))
            )
        )

        assertEquals(ApiResult.Success(id.toString()), result)

        val after = repository.getInvoiceById(id)!!
        assertEquals("INV-1-EDITED", after.invoice.invoiceNumber)
        assertEquals("IGST", after.invoice.taxType)
        assertEquals("MOHAN TRADERS", after.customer?.name)
        assertEquals(before.customer?.id, after.customer?.id)
        assertEquals(before.consignee?.id, after.consignee?.id)
        assertEquals(listOf("SHEET"), after.items.map { it.name })
        assertEquals(1, dao.getInvoices().size)
    }

    @Test
    fun `updateInvoice does not touch other invoices`() = runTest {
        val editedId = createAndGetId(form(invoiceNumber = "INV-1"))
        val otherId = createAndGetId(form(invoiceNumber = "INV-2"))
        val otherBefore = repository.getInvoiceById(otherId)

        repository.updateInvoice(editedId, form(customerName = "MOHAN TRADERS"))

        assertEquals(otherBefore, repository.getInvoiceById(otherId))
    }

    @Test
    fun `updateInvoice returns an error when the invoice does not exist`() = runTest {
        val result = repository.updateInvoice(999, form())

        assertEquals(ApiResult.Error("Invoice not found"), result)
        assertTrue(dao.getInvoices().isEmpty())
    }
}
