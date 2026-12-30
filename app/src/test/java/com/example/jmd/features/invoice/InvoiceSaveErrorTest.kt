package com.example.jmd.features.invoice

import com.example.core.localization.UiText
import com.example.core.network.ApiResult
import com.example.core.states.StateRepository
import com.example.core.states.UiEvent
import com.example.jmd.MainDispatcherRule
import com.example.jmd.R
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InvoiceSaveErrorTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val rawError = "SQLiteFullException: database or disk is full (code 13)"
    private val repository = mockk<InvoiceRepository>()

    private fun TestScope.collectEvents(viewModel: InvoiceViewModel): List<UiEvent> {
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.event.collect { events.add(it) }
        }
        return events
    }

    @Test
    fun `new invoice save failure shows a friendly message`() = runTest {
        coEvery { repository.createInvoice(any()) } returns ApiResult.Error(rawError)
        val viewModel = InvoiceViewModel(StateRepository(), repository)
        val events = collectEvents(viewModel)

        viewModel.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf<UiEvent>(UiEvent.ShowError(UiText(R.string.error_invoice_save))), events)
        assertFalse(viewModel.uistate.value.isLoading)
    }

    @Test
    fun `edited invoice save failure shows a friendly message`() = runTest {
        coEvery { repository.getInvoiceById(7) } returns savedInvoice(7)
        coEvery { repository.updateInvoice(7, any()) } returns ApiResult.Error(rawError)
        val viewModel = InvoiceViewModel(StateRepository(), repository)
        val events = collectEvents(viewModel)

        viewModel.loadInvoiceForEdit(7)
        advanceUntilIdle()
        assertTrue(viewModel.isEditMode)

        viewModel.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf<UiEvent>(UiEvent.ShowError(UiText(R.string.error_invoice_save))), events)
        coVerify(exactly = 1) { repository.updateInvoice(7, any()) }
        coVerify(exactly = 0) { repository.createInvoice(any()) }
    }

    @Test
    fun `successful save opens the preview`() = runTest {
        coEvery { repository.createInvoice(any()) } returns ApiResult.Success("5")
        val viewModel = InvoiceViewModel(StateRepository(), repository)
        val events = collectEvents(viewModel)

        viewModel.generateeInvoice()
        advanceUntilIdle()

        assertEquals(listOf<UiEvent>(UiEvent.NavigateToPreview("5")), events)
    }

    private fun savedInvoice(id: Int) = InvoiceWithFullData(
        invoice = InvoiceEntity(
            id = id,
            invoiceNumber = "INV-7",
            invoiceDate = "",
            challanNumber = "",
            challanDate = "",
            poNumber = "",
            poDate = "",
            transportation = "",
            weightApprox = "",
            customerId = 1,
            consigneeId = 1,
            selectedTax = 18,
            subtotal = 100.0,
            tax = 18.0,
            taxType = "IGST",
            total = 118.0
        ),
        customer = null,
        consignee = null,
        items = emptyList(),
        charges = emptyList()
    )
}
