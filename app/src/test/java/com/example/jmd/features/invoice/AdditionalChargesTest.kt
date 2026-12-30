package com.example.jmd.features.invoice

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import com.example.core.states.UiEvent
import com.example.jmd.MainDispatcherRule
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.doubles.inEnglish
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.utils.JsonParser
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Form -> real Room database -> bill ka HTML, teeno me same amount. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdditionalChargesTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: InvoiceRepositoryImpl

    private val up = StateModel("Uttar Pradesh", "09")
    private val maharashtra = StateModel("Maharashtra", "27")

    @Before
    fun setUp() {
        val executor = mainDispatcherRule.dispatcher.asExecutor()
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .setQueryExecutor(executor)
            .setTransactionExecutor(executor)
            .build()
        repository = InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())
    }

    @After
    fun tearDown() = database.close()

    private fun test(body: suspend TestScope.() -> Unit) =
        runTest(mainDispatcherRule.dispatcher) { body() }

    private fun viewModel() = InvoiceViewModel(StateRepository(), repository)

    /** Items step par khula naya bill: 10,000 ke items, 18% GST. */
    private fun TestScope.newBill(state: StateModel = up) = viewModel().also {
        it.startNewInvoice()
        advanceUntilIdle()
        it.onCustomerStateSelected(state)
        it.nextStep()
        it.nextStep()
        it.addItem(InvoiceItem("PIPE", 10.0, 1000.0, "NOS", "857"))
        it.onTaxSelected(18)
    }

    private fun InvoiceViewModel.addCharge(type: String, amount: String) {
        onChargeTypeSelected(type)
        onChargeAmountChange(amount)
        saveCharge()
    }

    private fun InvoiceViewModel.assertTotals(taxable: Double, tax: Double, total: Double) {
        assertEquals(taxable, formState.taxableValue, 0.001)
        assertEquals(tax, formState.tax, 0.001)
        assertEquals(total, formState.total, 0.001)
    }

    private suspend fun TestScope.saveAndLoad(viewModel: InvoiceViewModel): InvoiceWithFullData {
        viewModel.onNextClick()
        viewModel.generateAnyway() // these bills have no PO, name or address
        advanceUntilIdle()
        return database.invoiceDao().getLatestInvoice().single()
    }

    private suspend fun chargeRows() = database.invoiceDao().getInvoices().flatMap { it.charges }

    private fun html(saved: InvoiceWithFullData) = InvoiceHtmlGenerator().generate(
        ApplicationProvider.getApplicationContext<Context>(),
        InvoiceMapper.toRequestFromDB(saved)
    )

    /** Bill ki label wali rows, jaise "FREIGHT" to "1000.00". */
    private fun summaryRows(html: String): List<Pair<String, String>> =
        html.substringAfterLast("height:100%;\">").substringBefore("Amount Chargeable")
            .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            .split("</tr>")
            .map { row -> Regex("<b>(?:<i>)?([^<]+)").findAll(row).map { it.groupValues[1].trim() }.toList() }
            .filter { it.isNotEmpty() }
            .map { it.first() to it.last() }

    private fun TestScope.errorsOf(viewModel: InvoiceViewModel): List<String> {
        val errors = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.event.collect { if (it is UiEvent.ShowError) errors.add(it.message.inEnglish()) }
        }
        return errors
    }

    // ---------- CALCULATION ----------

    @Test
    fun `without charges the totals are the same as before`() = test {
        newBill().assertTotals(taxable = 10_000.0, tax = 1_800.0, total = 11_800.0)
    }

    @Test
    fun `GST is charged on items plus every charge`() = test {
        val viewModel = newBill()

        viewModel.addCharge("FREIGHT", "1000")
        viewModel.assertTotals(taxable = 11_000.0, tax = 1_980.0, total = 12_980.0)

        viewModel.addCharge("PACKAGING", "500")
        viewModel.assertTotals(taxable = 11_500.0, tax = 2_070.0, total = 13_570.0)

        assertEquals(10_000.0, viewModel.formState.subtotal, 0.0)
    }

    @Test
    fun `editing and removing charges or changing GST recalculates`() = test {
        val viewModel = newBill()
        viewModel.addCharge("FREIGHT", "1000")
        viewModel.addCharge("PACKAGING", "500")

        viewModel.editCharge(0)
        assertEquals("1000", viewModel.formState.chargeForm.amount)
        viewModel.onChargeAmountChange("2000.50")
        viewModel.saveCharge()
        assertEquals(
            listOf(AdditionalCharge("FREIGHT", 2000.5), AdditionalCharge("PACKAGING", 500.0)),
            viewModel.formState.charges
        )
        viewModel.assertTotals(taxable = 12_500.5, tax = 2_250.08, total = 14_750.58) // 1125.04 + 1125.04, as printed

        viewModel.removeChargeAt(0)
        viewModel.assertTotals(taxable = 10_500.0, tax = 1_890.0, total = 12_390.0)

        viewModel.onTaxSelected(5)
        viewModel.assertTotals(taxable = 10_500.0, tax = 525.0, total = 11_025.0)

        viewModel.removeChargeAt(0)
        viewModel.assertTotals(taxable = 10_000.0, tax = 500.0, total = 10_500.0)
    }

    // ---------- VALIDATION ----------

    @Test
    fun `invalid charges are refused with a message`() = test {
        val viewModel = newBill()
        val errors = errorsOf(viewModel)

        viewModel.saveCharge()
        advanceUntilIdle()
        assertNotNull(viewModel.formState.chargeForm.typeError)
        assertNotNull(viewModel.formState.chargeForm.amountError)

        val badAmounts = listOf("", " ", "0", "0.00", "-5", "abc", "1.234", "1,000", "NaN", "1e5", "9999999999")
        badAmounts.forEach {
            viewModel.addCharge("FREIGHT", it)
            advanceUntilIdle()
            assertNotNull("$it was accepted", viewModel.formState.chargeForm.amountError)
        }

        assertEquals(badAmounts.size + 1, errors.size)
        assertTrue(viewModel.formState.charges.isEmpty())
        viewModel.assertTotals(taxable = 10_000.0, tax = 1_800.0, total = 11_800.0)
    }

    @Test
    fun `an amount typed but not added stops the save`() = test {
        val viewModel = newBill()
        val errors = errorsOf(viewModel)
        viewModel.onChargeTypeSelected("FREIGHT")
        viewModel.onChargeAmountChange("1000")

        viewModel.onNextClick()
        advanceUntilIdle()

        assertEquals(1, errors.size)
        assertTrue(database.invoiceDao().getInvoices().isEmpty())

        viewModel.saveCharge()
        assertEquals(1, saveAndLoad(viewModel).charges.size)
    }

    // ---------- SAVE + HTML ----------

    @Test
    fun `CGST and SGST bill matches the form and the database`() = test {
        val viewModel = newBill()
        viewModel.addCharge("FREIGHT", "1000")
        viewModel.addCharge("PACKAGING", "500")

        val saved = saveAndLoad(viewModel)

        assertEquals(listOf("FREIGHT" to 1000.0, "PACKAGING" to 500.0), saved.charges.map { it.type to it.amount })
        assertEquals(10_000.0, saved.invoice.subtotal, 0.0)
        assertEquals(2_070.0, saved.invoice.tax, 0.0)
        assertEquals(13_570.0, saved.invoice.total, 0.0)
        assertEquals(
            listOf(
                "10000.00" to "10000.00",
                "FREIGHT" to "1000.00",
                "PACKAGING" to "500.00",
                "Taxable Amount" to "11500.00",
                "CGST @ 9 %" to "1035.00",
                "SGST @ 9 %" to "1035.00",
                "Total" to "13570.00"
            ),
            summaryRows(html(saved)).takeLast(7)
        )
    }

    @Test
    fun `IGST bill taxes the charges once`() = test {
        val viewModel = newBill(maharashtra)
        viewModel.addCharge("PACKAGING", "500")

        val saved = saveAndLoad(viewModel)

        assertEquals("IGST", saved.invoice.taxType)
        assertEquals(12_390.0, saved.invoice.total, 0.0)
        assertEquals(
            listOf(
                "10000.00" to "10000.00",
                "PACKAGING" to "500.00",
                "Taxable Amount" to "10500.00",
                "IGST @ 18 %" to "1890.00",
                "Total" to "12390.00"
            ),
            summaryRows(html(saved)).takeLast(5)
        )
    }

    @Test
    fun `round off still applies after the charges`() = test {
        val viewModel = newBill()
        viewModel.addCharge("FREIGHT", "100.25")
        viewModel.onRoundOffToggle(true)

        val saved = saveAndLoad(viewModel)

        assertEquals(11_918.0, saved.invoice.total, 0.0) // 11918.295
        assertEquals("Total" to "11918.00", summaryRows(html(saved)).last())
    }

    @Test
    fun `a bill without charges shows nothing extra`() = test {
        val saved = saveAndLoad(newBill())
        val html = html(saved)

        assertTrue(saved.charges.isEmpty())
        assertFalse(html.contains("Taxable Amount"))
        assertEquals(
            listOf("CGST @ 9 %" to "900.00", "SGST @ 9 %" to "900.00", "Total" to "11800.00"),
            summaryRows(html).takeLast(3)
        )
    }

    // ---------- FORM = DATABASE = BILL ----------

    @Test
    fun `form, database and bill agree to the paisa`() = test {
        for (state in listOf(up, maharashtra)) for (slab in listOf(5, 12, 18, 28)) {
            for (roundOff in listOf(false, true)) for (rate in listOf(100.05, 33.35, 0.07, 999.99, 12500.5)) {

                val viewModel = newBill(state)
                viewModel.updateItem(0, InvoiceItem("PIPE", 1.0, rate, "NOS", "857"))
                viewModel.addCharge("FREIGHT", "10.15")
                viewModel.onTaxSelected(slab)
                viewModel.onRoundOffToggle(roundOff)
                val shown = viewModel.formState

                val saved = saveAndLoad(viewModel)
                val case = "${state.stateCode} $slab% $rate roundOff=$roundOff"

                assertEquals(case, shown.total, saved.invoice.total, 0.0)
                assertEquals(case, shown.tax, saved.invoice.tax, 0.0)
                assertEquals(case, "%.2f".format(shown.total), summaryRows(html(saved)).last().second)
            }
        }
    }

    @Test
    fun `total follows the state of the buyer`() = test {
        val viewModel = newBill(maharashtra)
        viewModel.updateItem(0, InvoiceItem("PIPE", 1.0, 100.05, "NOS", "857"))
        assertEquals(118.06, viewModel.formState.total, 0.0) // IGST 18.01

        viewModel.onCustomerStateSelected(up)
        assertEquals(118.05, viewModel.formState.total, 0.0) // CGST 9.00 + SGST 9.00
    }

    @Test
    fun `half of 5 percent GST is printed with its decimal`() = test {
        val viewModel = newBill()
        viewModel.onTaxSelected(5)

        assertEquals(
            listOf("CGST @ 2.5 %" to "250.00", "SGST @ 2.5 %" to "250.00", "Total" to "10500.00"),
            summaryRows(html(saveAndLoad(viewModel))).takeLast(3)
        )
    }

    @Test
    fun `IGST rate is printed without a decimal`() = test {
        for (slab in listOf(5, 12, 18, 28)) {
            val viewModel = newBill(maharashtra)
            viewModel.onTaxSelected(slab)

            val html = html(saveAndLoad(viewModel))

            assertTrue(html.contains("<b><i>$slab %</i></b>"))
            assertFalse(html.contains("$slab.0 %"))
        }
    }

    // ---------- EDIT ----------

    @Test
    fun `saved charges can be reopened, changed and removed`() = test {
        val first = newBill()
        first.addCharge("FREIGHT", "1000")
        first.addCharge("PACKAGING", "500")
        val id = saveAndLoad(first).invoice.id

        val other = newBill()
        other.addCharge("INSURANCE", "50")
        saveAndLoad(other)

        val edit = viewModel()
        edit.loadInvoiceForEdit(id)
        advanceUntilIdle()
        assertEquals(first.formState.charges, edit.formState.charges)
        edit.assertTotals(taxable = 11_500.0, tax = 2_070.0, total = 13_570.0)

        edit.removeChargeAt(1)
        edit.editCharge(0)
        edit.onChargeAmountChange("2000")
        edit.saveCharge()
        edit.nextStep()
        edit.nextStep()
        edit.onNextClick()
        edit.generateAnyway()
        advanceUntilIdle()

        val saved = database.invoiceDao().getInvoiceById(id)!!
        assertEquals(listOf("FREIGHT" to 2000.0), saved.charges.map { it.type to it.amount })
        assertEquals(14_160.0, saved.invoice.total, 0.0)
        assertEquals("Total" to "14160.00", summaryRows(html(saved)).last())
        assertEquals(listOf("FREIGHT", "INSURANCE"), chargeRows().map { it.type })
    }

    @Test
    fun `deleting an invoice deletes its charges`() = test {
        val viewModel = newBill()
        viewModel.addCharge("FREIGHT", "1000")
        val id = saveAndLoad(viewModel).invoice.id

        val db = database.openHelper.writableDatabase
        db.execSQL("DELETE FROM invoice WHERE id = $id")

        db.query("SELECT COUNT(*) FROM invoice_charge").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    // ---------- PO SCAN ----------

    @Test
    fun `charges work on a bill filled from a PO scan`() = test {
        val viewModel = viewModel()
        viewModel.prefillFromPo(
            InvoicePrefill(
                customer = CustomerFormState(name = "AMM", state = up),
                order = OrderFormState(poNumber = "PO-118"),
                items = listOf(InvoiceItem("PIPE", 10.0, 1000.0, "NOS", "857")),
                taxRate = 18
            )
        )
        viewModel.startNewInvoice()
        advanceUntilIdle()
        viewModel.nextStep()
        viewModel.nextStep()
        assertEquals(InvoiceStep.ITEMS, viewModel.formState.step)

        viewModel.addCharge("FREIGHT", "1000")
        val saved = saveAndLoad(viewModel)

        assertEquals("PO-118", saved.invoice.poNumber)
        assertEquals(12_980.0, saved.invoice.total, 0.0)
        assertNull(viewModel.formState.chargeForm.type)
    }
}
