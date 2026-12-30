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
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.InvoiceValidator
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.utils.JsonParser
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The check behind "Generate Invoice", with the real database, for manual and PO scan bills. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MandatoryFieldsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: InvoiceRepositoryImpl

    private val states = StateRepository().getStates()
    private val up = states.first { it.stateCode == "09" }
    private val bihar = states.first { it.stateName == "Bihar" }

    private val angle = InvoiceItem("MS Angle", 10.0, 100.0, "NOS", "7216")
    private val pipe = InvoiceItem("Pipe", 2.0, 50.5, "MTR", "7306")

    private val complete = InvoiceFormState(
        customer = CustomerFormState(
            name = "AMM", address = "RAILWAY, KANPUR", gstin = "09AAACJ1234A1Z9", state = up,
            consigneeState = ConsigneeFormState(
                Consgineename = "STORES", Consigneeaddress = "PATNA", Consigneestate = bihar
            )
        ),
        order = OrderFormState(poNumber = "4500118", poDate = "19/6/2025"),
        items = listOf(angle, pipe),
        selectedTax = 18,
        stateList = states
    )

    @Before
    fun setUp() {
        val executor = mainDispatcherRule.dispatcher.asExecutor()
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().setQueryExecutor(executor).setTransactionExecutor(executor).build()
        repository = InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())
    }

    @After
    fun tearDown() = database.close()

    private fun test(body: suspend TestScope.() -> Unit) = runTest(mainDispatcherRule.dispatcher) { body() }

    private fun missing(form: InvoiceFormState) = InvoiceValidator.validate(form).map { it.label.inEnglish() }

    private fun InvoiceFormState.buyer(change: CustomerFormState.() -> CustomerFormState) =
        copy(customer = customer.change())

    private fun InvoiceFormState.consignee(change: ConsigneeFormState.() -> ConsigneeFormState) =
        buyer { copy(consigneeState = consigneeState.change()) }

    private fun InvoiceFormState.po(number: String = order.poNumber, date: String = order.poDate) =
        copy(order = order.copy(poNumber = number, poDate = date))

    private fun InvoiceFormState.second(item: InvoiceItem) = copy(items = listOf(angle, item))

    // ── The rules ───────────────────────────────────────────────

    @Test
    fun `a complete bill has no problems`() {
        assertThat(missing(complete)).isEmpty()
        assertThat(missing(complete.po(number = " 4500118 "))).isEmpty()
        assertThat(missing(complete.buyer { copy(gstin = " 09aaacj1234a1z9 ") })).isEmpty()
        listOf(5, 12, 18, 28).forEach { assertThat(missing(complete.copy(selectedTax = it))).isEmpty() }
        assertThat(missing(complete.second(pipe.copy(qty = 0.5, price = 0.01)))).isEmpty()
    }

    @Test
    fun `each missing or invalid field is reported by its own name only`() {
        mapOf(
            complete.po(number = " ") to "PO Number",
            complete.po(number = "PO/118") to "PO Number (not valid)",
            complete.po(date = "") to "PO Date",
            complete.po(date = "31/2/2025") to "PO Date (not valid)",
            complete.po(date = "19-Jun-25") to "PO Date (not valid)",
            complete.buyer { copy(gstin = " ") } to "Buyer GSTIN",
            complete.buyer { copy(gstin = "09AAACJ1234A1Z") } to "Buyer GSTIN (not valid)",
            complete.buyer { copy(gstin = "09AAACJ1234A1Z91") } to "Buyer GSTIN (not valid)",
            complete.buyer { copy(gstin = "AAAAAAAAAAAAAAA") } to "Buyer GSTIN (not valid)",
            // One wrong character, caught by the check digit.
            complete.buyer { copy(gstin = "09AAACJ1234A1ZA") } to "Buyer GSTIN (not valid)",
            complete.buyer { copy(name = "  ") } to "Buyer Name",
            complete.buyer { copy(address = "\n ") } to "Buyer Address",
            complete.buyer { copy(state = null) } to "Buyer State",
            complete.buyer { copy(state = StateModel("Nowhere", "")) } to "Buyer State (not valid)",
            complete.consignee { copy(Consgineename = "") } to "Consignee Name",
            complete.consignee { copy(Consigneeaddress = " ") } to "Consignee Address",
            complete.consignee { copy(Consigneestate = null) } to "Consignee State",
            complete.second(pipe.copy(name = " ")) to "Item 2 – Description",
            complete.second(pipe.copy(hsn = " ")) to "Item 2 – HSN/SAC",
            complete.second(pipe.copy(unit = "")) to "Item 2 – Unit",
            complete.second(pipe.copy(qty = 0.0)) to "Item 2 – Quantity",
            complete.second(pipe.copy(qty = -1.0)) to "Item 2 – Quantity (not valid)",
            complete.second(pipe.copy(price = 0.0)) to "Item 2 – Rate",
            complete.second(pipe.copy(price = Double.NaN)) to "Item 2 – Rate (not valid)",
            complete.copy(selectedTax = null) to "GST Rate (all items)",
            complete.copy(selectedTax = 7) to "GST Rate (all items) (not valid)",
            complete.copy(items = emptyList()) to "Items (no item added)"
        ).forEach { (form, label) -> assertWithMessage(label).that(missing(form)).containsExactly(label) }
    }

    @Test
    fun `problems of several items and steps are all listed in step order`() {
        val form = complete.po(date = "").buyer { copy(state = null) }.consignee { copy(Consigneeaddress = "") }
            .copy(items = listOf(angle.copy(hsn = ""), pipe.copy(unit = "", price = 0.0)))

        assertThat(missing(form)).containsExactly(
            "Buyer State", "Consignee Address", "PO Date", "Item 1 – HSN/SAC", "Item 2 – Unit", "Item 2 – Rate"
        ).inOrder()
    }

    @Test
    fun `a consignee that is the same as the buyer is not asked for twice`() {
        val form = complete.buyer {
            copy(state = null, isSameAsBuyer = true, consigneeState = ConsigneeFormState(Consigneestate = null))
        }
        assertThat(missing(form)).containsExactly("Buyer State")
    }

    // ── The two workflows ───────────────────────────────────────

    /** Types the bill in by hand. */
    private fun manual(form: InvoiceFormState) = InvoiceViewModel(StateRepository(), repository).apply {
        val customer = form.customer
        onCustomerGstinChange(customer.gstin)
        onCustomerNameChange(customer.name)
        onCustomerAddressChange(customer.address)
        customer.state?.let(::onCustomerStateSelected)
        updateCustomer { it.copy(consigneeState = customer.consigneeState) }
        onEvent(InvoiceFormEvent.PoNumberChanged(form.order.poNumber))
        onEvent(InvoiceFormEvent.PoDateChanged(form.order.poDate))
        form.items.forEach(::addItem)
        form.selectedTax?.let(::onTaxSelected)
    }

    private fun scanned(form: InvoiceFormState) = InvoiceViewModel(StateRepository(), repository).apply {
        prefillFromPo(InvoicePrefill(form.customer, form.order, form.items, form.selectedTax))
    }

    /** Runs the same check for a manual and a scanned bill, on the last step. */
    private fun inBothFlows(
        form: InvoiceFormState,
        check: suspend TestScope.(viewModel: InvoiceViewModel, events: List<UiEvent>) -> Unit
    ) = test {
        listOf(manual(form), scanned(form)).forEach { viewModel ->
            val events = mutableListOf<UiEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.event.collect(events::add) }

            viewModel.startNewInvoice()
            advanceUntilIdle()
            viewModel.onNextClick()
            viewModel.onNextClick()
            assertThat(viewModel.formState.step).isEqualTo(InvoiceStep.ITEMS)

            check(viewModel, events)
        }
    }

    private suspend fun TestScope.saved() =
        database.invoiceDao().getInvoices().also { advanceUntilIdle() }

    @Test
    fun `a complete bill is saved without a dialog`() = inBothFlows(complete) { viewModel, events ->
        val before = saved().size

        viewModel.onNextClick()
        assertThat(viewModel.missingFields).isEmpty()
        advanceUntilIdle()

        assertThat(events.filterIsInstance<UiEvent.NavigateToPreview>()).hasSize(1)
        assertThat(saved()).hasSize(before + 1)
    }

    private val incomplete = complete.po(date = "").buyer { copy(state = null) }
        .copy(items = listOf(angle, pipe.copy(hsn = "")), selectedTax = null)

    @Test
    fun `Yes opens the first step, keeps the data and checks everything again`() =
        inBothFlows(incomplete) { viewModel, events ->
            val before = saved().size

            viewModel.onNextClick()
            assertThat(viewModel.missingFields.map { it.label.inEnglish() }).containsExactly(
                "Buyer State", "PO Date", "Item 2 – HSN/SAC", "GST Rate (all items)"
            ).inOrder()
            assertThat(viewModel.highlightedProblems).isEmpty()

            val entered = viewModel.formState
            viewModel.fillMissingFields()
            advanceUntilIdle()

            assertThat(viewModel.missingFields).isEmpty()
            assertThat(viewModel.formState).isEqualTo(entered.copy(step = InvoiceStep.CUSTOMER))
            assertThat(viewModel.problemToShow?.label?.inEnglish()).isEqualTo("Buyer State")
            assertThat(viewModel.highlightedProblems).hasSize(4)
            assertThat(saved()).hasSize(before)

            // Corrects one field per step; the others stay marked.
            viewModel.onCustomerStateSelected(up)
            assertThat(viewModel.highlightedProblems.map { it.label.inEnglish() }).doesNotContain("Buyer State")
            viewModel.onNextClick()
            viewModel.onEvent(InvoiceFormEvent.PoDateChanged("1/7/2025"))
            viewModel.onNextClick()
            viewModel.updateItem(1, pipe)

            viewModel.onNextClick()
            assertThat(viewModel.missingFields.map { it.label.inEnglish() }).containsExactly("GST Rate (all items)")
            viewModel.fillMissingFields()
            assertThat(viewModel.formState.step).isEqualTo(InvoiceStep.ITEMS)

            viewModel.onTaxSelected(18)
            assertThat(viewModel.highlightedProblems).isEmpty()
            viewModel.onNextClick()
            advanceUntilIdle()

            assertThat(viewModel.missingFields).isEmpty()
            assertThat(events.filterIsInstance<UiEvent.NavigateToPreview>()).hasSize(1)
            val bill = database.invoiceDao().getLatestInvoice().single()
            assertThat(bill.customer!!.stateId).isEqualTo("09")
            assertThat(bill.invoice.poDate).isEqualTo("1/7/2025")
            assertThat(bill.invoice.total).isEqualTo(1299.18) // 1101 + 99.09 + 99.09
        }

    @Test
    fun `No saves the bill once with the missing fields left empty`() = inBothFlows(
        InvoiceFormState(items = listOf(InvoiceItem("", 2.0, 100.0, "", "")))
    ) { viewModel, events ->
        val before = saved().size

        viewModel.onNextClick()
        assertThat(viewModel.missingFields).hasSize(13)
        repeat(3) { viewModel.generateAnyway() }
        repeat(2) { viewModel.onNextClick() }
        advanceUntilIdle()

        assertThat(events.filterIsInstance<UiEvent.NavigateToPreview>()).hasSize(1)
        assertThat(saved()).hasSize(before + 1)

        val bill = database.invoiceDao().getLatestInvoice().single()
        assertThat(bill.customer!!.name).isEmpty()
        assertThat(bill.customer!!.stateId).isEmpty()
        assertThat(bill.consignee!!.address).isEmpty()
        assertThat(bill.invoice.poNumber).isEmpty()
        assertThat(bill.invoice.poDate).isEmpty()
        assertThat(bill.invoice.selectedTax).isEqualTo(0)
        assertThat(bill.invoice.total).isEqualTo(200.0)

        // The printed bill still opens.
        val html = InvoiceHtmlGenerator().generate(
            ApplicationProvider.getApplicationContext<Context>(), InvoiceMapper.toRequestFromDB(bill)
        )
        assertThat(html).contains("200.00")
        assertThat(html).doesNotContain("null")
    }

    @Test
    fun `a bill without items can also be saved when the user insists`() =
        inBothFlows(complete.copy(items = emptyList())) { viewModel, _ ->
            viewModel.onNextClick()
            assertThat(viewModel.missingFields.map { it.label.inEnglish() }).containsExactly("Items (no item added)")
            viewModel.generateAnyway()
            advanceUntilIdle()

            val bill = database.invoiceDao().getLatestInvoice().single()
            assertThat(bill.items).isEmpty()
            InvoiceHtmlGenerator().generate(
                ApplicationProvider.getApplicationContext<Context>(), InvoiceMapper.toRequestFromDB(bill)
            )
        }

    @Test
    fun `closing the dialog saves nothing and marks nothing`() = inBothFlows(incomplete) { viewModel, _ ->
        val before = saved().size
        viewModel.onNextClick()
        viewModel.dismissMissingFields()
        viewModel.generateAnyway()
        advanceUntilIdle()

        assertThat(viewModel.highlightedProblems).isEmpty()
        assertThat(saved()).hasSize(before)
    }

    @Test
    fun `a new scan does not start with the last bill's marks`() = test {
        val viewModel = scanned(incomplete.copy(step = InvoiceStep.ITEMS))
        viewModel.nextStep()
        viewModel.nextStep()
        viewModel.onNextClick()
        viewModel.fillMissingFields()
        assertThat(viewModel.highlightedProblems).isNotEmpty()

        viewModel.prefillFromPo(InvoicePrefill(CustomerFormState(), OrderFormState(), emptyList(), null))
        assertThat(viewModel.highlightedProblems).isEmpty()
    }

    @Test
    fun `an incomplete saved bill is checked again when it is edited`() = test {
        val first = scanned(incomplete)
        first.nextStep()
        first.nextStep()
        first.onNextClick()
        first.generateAnyway()
        advanceUntilIdle()
        val id = database.invoiceDao().getLatestInvoice().single().invoice.id

        val edit = InvoiceViewModel(StateRepository(), repository)
        edit.loadInvoiceForEdit(id)
        advanceUntilIdle()
        edit.nextStep()
        edit.nextStep()
        edit.onNextClick()

        assertThat(edit.missingFields.map { it.label.inEnglish() }).containsExactly(
            "Buyer State", "PO Date", "Item 2 – HSN/SAC", "GST Rate (all items)"
        ).inOrder()
    }
}
