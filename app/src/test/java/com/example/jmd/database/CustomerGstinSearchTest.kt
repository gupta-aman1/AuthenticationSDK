package com.example.jmd.database

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.features.invoice.data.local.dao.InvoiceDao
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomerGstinSearchTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var dao: InvoiceDao

    private fun customer(
        name: String,
        gstin: String,
        address: String = "PLOT 1",
        phone: String = "9999999999",
        stateId: String = "09",
        stateName: String = "Uttar Pradesh"
    ) = CustomerEntity(
        name = name,
        phone = phone,
        address = address,
        gstin = gstin,
        stateId = stateId,
        stateName = stateName
    )

    @Before
    fun setup() {

        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        dao = database.invoiceDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `ek hi gstin ke saare alag customers list me aate hain`() = runTest {

        val gstin = "09AAACJ1234A1Z5"

        dao.insertCustomer(customer("RAM TRADERS", gstin, address = "PLOT 1"))
        dao.insertCustomer(customer("RAM TRADERS UNIT 2", gstin, address = "PLOT 2"))
        dao.insertCustomer(customer("RAM TRADERS", gstin, address = "PLOT 3"))

        val result = dao.searchCustomersByGstin("09AAACJ")

        assertEquals(3, result.size)

        val addresses = result.map { it.address }.toSet()
        assertEquals(setOf("PLOT 1", "PLOT 2", "PLOT 3"), addresses)
    }

    @Test
    fun `bilkul same customer baar baar save ho to ek hi baar dikhta hai`() = runTest {

        val gstin = "09AAACJ1234A1Z5"

        // har invoice ek naya row banata hai — 4 identical saves
        repeat(4) {
            dao.insertCustomer(customer("RAM TRADERS", gstin))
        }

        val result = dao.searchCustomersByGstin("09")

        assertEquals(1, result.size)
        assertEquals("RAM TRADERS", result[0].name)
    }

    @Test
    fun `alag gstin wale customers result me nahi aate`() = runTest {

        dao.insertCustomer(customer("RAM TRADERS", "09AAACJ1234A1Z5"))
        dao.insertCustomer(customer("SHYAM STEEL", "27BBBCJ9999B1Z9"))

        val result = dao.searchCustomersByGstin("09")

        assertEquals(1, result.size)
        assertEquals("RAM TRADERS", result[0].name)
    }

    @Test
    fun `partial gstin prefix se search chalti hai`() = runTest {

        dao.insertCustomer(customer("RAM TRADERS", "09AAACJ1234A1Z5"))

        assertEquals(1, dao.searchCustomersByGstin("09A").size)
        assertEquals(1, dao.searchCustomersByGstin("09AAACJ1234A1Z5").size)
        assertTrue(dao.searchCustomersByGstin("27").isEmpty())
    }

    @Test
    fun `latest record pehle aata hai`() = runTest {

        val gstin = "09AAACJ1234A1Z5"

        dao.insertCustomer(customer("PURANA NAAM", gstin, address = "PLOT 1"))
        dao.insertCustomer(customer("NAYA NAAM", gstin, address = "PLOT 2"))

        val result = dao.searchCustomersByGstin("09")

        assertEquals("NAYA NAAM", result[0].name)
    }
}
