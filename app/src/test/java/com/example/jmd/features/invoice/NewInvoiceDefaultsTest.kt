package com.example.jmd.features.invoice

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.network.ApiResult
import com.example.core.states.StateRepository
import com.example.core.states.UiEvent
import com.example.jmd.MainDispatcherRule
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.doubles.inEnglish
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.utils.DateFormatter
import com.example.jmd.utils.JsonParser
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Naye bill ke defaults, real Room database par — manual aur PO scan dono flow. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewInvoiceDefaultsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: InvoiceRepositoryImpl

    @Before
    fun setUp() {
        // Queries test dispatcher par, taaki advanceUntilIdle unka wait kare
        database = databaseOn(mainDispatcherRule.dispatcher.asExecutor())
        repository = repositoryOn(database)
    }

    @After
    fun tearDown() = database.close()

    private fun databaseOn(executor: java.util.concurrent.Executor) = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        AppDatabase::class.java
    )
        .allowMainThreadQueries()
        .setQueryExecutor(executor)
        .setTransactionExecutor(executor)
        .build()

    private fun repositoryOn(database: AppDatabase) =
        InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())

    private val item = InvoiceItem("PIPE", 2.0, 50.0, "NOS", "857")

    private fun form(number: String, challan: String = number) = InvoiceFormState(
        order = OrderFormState(
            invoiceNumber = number,
            invoiceDate = "1/4/2026",
            challanNumber = challan,
            challanDate = "2/4/2026"
        ),
        items = listOf(item),
        selectedTax = 18
    )

    private suspend fun save(number: String, challan: String = number): Int =
        (repository.createInvoice(form(number, challan)) as ApiResult.Success).data.toInt()

    private suspend fun savedNumbers() = database.invoiceDao().getInvoices().map { it.invoice.invoiceNumber }

    private val poPrefill = InvoicePrefill(
        customer = CustomerFormState(name = "AMM", address = "NORTH CENTRAL RAILWAY"),
        order = OrderFormState(poNumber = "PO-118", poDate = "19/6/2025"),
        items = listOf(item),
        taxRate = 18
    )

    private fun TestScope.manualFlow() = InvoiceViewModel(StateRepository(), repository).also {
        it.startNewInvoice()
        advanceUntilIdle()
    }

    private fun TestScope.poFlow() = InvoiceViewModel(StateRepository(), repository).also {
        it.prefillFromPo(poPrefill)
        it.startNewInvoice()
        advanceUntilIdle()
    }

    private fun TestScope.collectEvents(viewModel: InvoiceViewModel): List<UiEvent> {
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.event.collect { events.add(it) }
        }
        return events
    }

    private fun assertDefaults(viewModel: InvoiceViewModel, previous: String, next: String) {
        val order = viewModel.formState.order
        assertEquals(previous, order.previousInvoiceNumber)
        assertEquals(next, order.invoiceNumber)
        assertEquals(next, order.challanNumber)
        assertEquals(DateFormatter.today(), order.invoiceDate)
        assertEquals(DateFormatter.today(), order.challanDate)
    }

    // ---------- DONO FLOW ----------

    @Test
    fun `first invoice has no previous number in both flows`() = runTest(mainDispatcherRule.dispatcher) {
        assertDefaults(manualFlow(), previous = "", next = "INV-001")
        assertDefaults(poFlow(), previous = "", next = "INV-001")
    }

    @Test
    fun `next number follows the latest saved invoice in both flows`() = runTest(mainDispatcherRule.dispatcher) {
        save("JMD-0044")
        save("JMD-0045")

        assertDefaults(manualFlow(), previous = "JMD-0045", next = "JMD-0046")
        assertDefaults(poFlow(), previous = "JMD-0045", next = "JMD-0046")
    }

    @Test
    fun `PO values stay intact beside the defaults`() = runTest(mainDispatcherRule.dispatcher) {
        val form = poFlow().formState

        assertEquals("PO-118", form.order.poNumber)
        assertEquals("19/6/2025", form.order.poDate)
        assertEquals("AMM", form.customer.name)
        assertEquals("NORTH CENTRAL RAILWAY", form.customer.address)
        assertEquals(listOf(item), form.items)
        assertEquals(118.0, form.total, 0.0)
    }

    @Test
    fun `scanning again in the same session keeps the number and manual edits`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = poFlow()
            viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("DC-7"))
            viewModel.onEvent(InvoiceFormEvent.ChallanDateChanged("1/9/2026"))

            viewModel.prefillFromPo(poPrefill.copy(order = OrderFormState(poNumber = "PO-119")))
            viewModel.startNewInvoice()
            advanceUntilIdle()

            val order = viewModel.formState.order
            assertEquals("INV-001", order.invoiceNumber)
            assertEquals("DC-7", order.challanNumber)
            assertEquals("1/9/2026", order.challanDate)
            assertEquals("PO-119", order.poNumber)
            assertEquals("", order.poDate)
        }

    // ---------- SESSION ----------

    @Test
    fun `moving between steps does not change the number`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = manualFlow()
        save("INV-001")

        viewModel.onNextClick()
        viewModel.onNextClick()
        viewModel.previousStep()
        viewModel.previousStep()
        viewModel.startNewInvoice()
        advanceUntilIdle()

        assertDefaults(viewModel, previous = "", next = "INV-001")
    }

    @Test
    fun `an abandoned invoice does not use up its number`() = runTest(mainDispatcherRule.dispatcher) {
        save("INV-001")
        manualFlow()

        assertDefaults(manualFlow(), previous = "INV-001", next = "INV-002")
        assertEquals(listOf("INV-001"), savedNumbers())
    }

    @Test
    fun `a number already used by an older invoice is skipped`() = runTest(mainDispatcherRule.dispatcher) {
        save("INV-002")
        save("inv-003 ")
        save("INV-001")

        assertDefaults(manualFlow(), previous = "INV-001", next = "INV-004")
    }

    @Test
    fun `blank numbers stop the user before the items step`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = manualFlow()
        viewModel.onNextClick()
        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged(" "))

        viewModel.onNextClick()

        assertEquals(InvoiceStep.ORDER_DETAILS, viewModel.formState.step)
        assertNotNull(viewModel.formState.order.invoiceNumberError)
        assertNotNull(viewModel.formState.order.challanNumberError)

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-9"))
        viewModel.onNextClick()

        assertEquals(InvoiceStep.ITEMS, viewModel.formState.step)
    }

    // ---------- CONFLICT ----------

    @Test
    fun `when the suggested number gets taken a fresh one is offered`() = runTest(mainDispatcherRule.dispatcher) {
        val first = poFlow()
        val second = poFlow()
        val events = collectEvents(second)

        first.generateeInvoice()
        advanceUntilIdle()
        second.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf("INV-001"), savedNumbers())
        assertDefaults(second, previous = "INV-001", next = "INV-002")
        assertEquals(InvoiceStep.ORDER_DETAILS, second.formState.step)
        assertTrue((events.single() as UiEvent.ShowError).message.inEnglish().contains("INV-002"))

        second.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf("INV-001", "INV-002"), savedNumbers())
    }

    @Test
    fun `a duplicate typed by the user is reported and not replaced`() = runTest(mainDispatcherRule.dispatcher) {
        save("INV-001")
        val viewModel = manualFlow()
        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-001"))

        viewModel.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf("INV-001"), savedNumbers())
        assertEquals("INV-001", viewModel.formState.order.invoiceNumber)
        assertNotNull(viewModel.formState.order.invoiceNumberError)
    }

    @Test
    fun `only one of many simultaneous saves gets the number`() {
        val realDatabase = databaseOn(Dispatchers.IO.asExecutor())
        try {
            val results = runBlocking {
                val shared = repositoryOn(realDatabase)
                List(20) { async(Dispatchers.IO) { shared.createInvoice(form("INV-001")) } }.awaitAll()
            }

            assertEquals(1, results.count { it is ApiResult.Success })
            assertEquals(19, results.count { it == ApiResult.Error(InvoiceRepository.DUPLICATE_INVOICE_NUMBER) })
        } finally {
            realDatabase.close()
        }
    }

    // ---------- EDIT ----------

    @Test
    fun `edit keeps every saved value`() = runTest(mainDispatcherRule.dispatcher) {
        val id = save("INV-001", challan = "DC-1")
        save("INV-002")
        val viewModel = InvoiceViewModel(StateRepository(), repository)

        viewModel.loadInvoiceForEdit(id)
        advanceUntilIdle()
        viewModel.startNewInvoice()
        advanceUntilIdle()

        val order = viewModel.formState.order
        assertEquals("INV-001", order.invoiceNumber)
        assertEquals("DC-1", order.challanNumber)
        assertEquals("1/4/2026", order.invoiceDate)
        assertEquals("2/4/2026", order.challanDate)
        assertNull(order.previousInvoiceNumber)

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-009"))
        assertEquals("DC-1", viewModel.formState.order.challanNumber)
    }

    @Test
    fun `edit cannot take another invoice's number`() = runTest(mainDispatcherRule.dispatcher) {
        val id = save("INV-001")
        save("INV-002")

        assertEquals(
            ApiResult.Error(InvoiceRepository.DUPLICATE_INVOICE_NUMBER),
            repository.updateInvoice(id, form("INV-002"))
        )
        assertEquals(ApiResult.Success(id.toString()), repository.updateInvoice(id, form("INV-001")))
        assertEquals(listOf("INV-001", "INV-002"), savedNumbers())
    }

    @Test
    fun `an old duplicate can still be edited without changing its number`() =
        runTest(mainDispatcherRule.dispatcher) {
            val id = save("INV-001")
            val otherId = save("INV-002")
            val dao = database.invoiceDao()
            dao.updateInvoice(dao.getInvoiceById(otherId)!!.invoice.copy(invoiceNumber = "INV-001"))

            assertEquals(ApiResult.Success(id.toString()), repository.updateInvoice(id, form("INV-001")))
        }
}
