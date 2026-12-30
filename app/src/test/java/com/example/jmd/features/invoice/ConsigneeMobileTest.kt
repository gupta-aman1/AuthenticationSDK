package com.example.jmd.features.invoice

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.network.ApiResult
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.utils.JsonParser
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Form -> real Room database -> tax invoice HTML. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConsigneeMobileTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: AppDatabase
    private lateinit var repository: InvoiceRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())
    }

    @After
    fun tearDown() = database.close()

    private fun form(phone: String) = InvoiceFormState(
        customer = CustomerFormState(
            name = "RAM TRADERS",
            phone = "9000000001",
            consigneeState = ConsigneeFormState(Consgineename = "SHYAM STEEL", Consgineephone = phone)
        )
    )

    private suspend fun save(phone: String) =
        (repository.createInvoice(form(phone)) as ApiResult.Success).data.toInt()

    private suspend fun html(id: Int) = InvoiceHtmlGenerator()
        .generate(context, InvoiceMapper.toRequestFromDB(repository.getInvoiceById(id)!!))

    private val mobileLine = "<br/>\n            MOBILE: 9876543210"

    @Test
    fun `saved mobile is printed in the consignee block only`() = runTest {
        val id = save("9876543210")

        assertEquals("9876543210", repository.getInvoiceById(id)!!.consignee?.phone)

        val html = html(id)
        val consignee = html.substringAfter("CONSIGNEE (SHIP TO)").substringBefore("</td>")
        assertEquals(2, consignee.split(mobileLine).size)
        assertEquals(2, html.split("MOBILE:").size)
    }

    @Test
    fun `without a mobile the bill has nothing extra`() = runTest {
        val blank = html(save(" "))

        assertFalse(blank.contains("MOBILE:"))
        assertFalse(blank.contains("consignee_phone"))
        assertEquals(html(save("9876543210")).replace(mobileLine, ""), blank)
    }

    @Test
    fun `changing or clearing the mobile in edit updates the bill`() = runTest {
        val id = save("9876543210")

        repository.updateInvoice(id, form("9123456789"))
        assertEquals(true, html(id).contains("MOBILE: 9123456789"))

        repository.updateInvoice(id, form(""))
        assertFalse(html(id).contains("MOBILE:"))
    }
}
