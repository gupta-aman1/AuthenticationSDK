package com.example.jmd.features.invoice

import com.example.core.states.StateRepository
import com.example.jmd.doubles.FakeInvoiceRepository
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class InvoiceChallanMirrorTest {

    private lateinit var viewModel: InvoiceViewModel

    @Before
    fun setUp() {
        viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())
    }

    @Test
    fun `invoice number challan me mirror hota hai par date nahi`() {

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceDateChanged("5/9/2026"))

        assertEquals("INV-101", viewModel.formState.order.challanNumber)
        assertEquals("", viewModel.formState.order.challanDate)
    }

    @Test
    fun `jitni baar invoice badle utni baar challan bhi update hota hai`() {

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceDateChanged("5/9/2026"))

        assertEquals("INV-101", viewModel.formState.order.challanNumber)
        assertEquals("", viewModel.formState.order.challanDate)

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-102"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceDateChanged("6/9/2026"))

        assertEquals("INV-102", viewModel.formState.order.challanNumber)
        assertEquals("", viewModel.formState.order.challanDate)

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-103"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceDateChanged("7/9/2026"))

        assertEquals("INV-103", viewModel.formState.order.challanNumber)
        assertEquals("", viewModel.formState.order.challanDate)
    }

    @Test
    fun `challan ko manually change kiya ja sakta hai`() {

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceDateChanged("5/9/2026"))

        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("DC-77"))
        viewModel.onEvent(InvoiceFormEvent.ChallanDateChanged("1/9/2026"))

        assertEquals("DC-77", viewModel.formState.order.challanNumber)
        assertEquals("1/9/2026", viewModel.formState.order.challanDate)

        // invoice apni value pe hi rehta hai, ulta effect nahi hota
        assertEquals("INV-101", viewModel.formState.order.invoiceNumber)
        assertEquals("5/9/2026", viewModel.formState.order.invoiceDate)
    }

    @Test
    fun `manual challan edit invoice badalne par bhi bana rehta hai`() {

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("DC-77"))

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-102"))

        assertEquals("DC-77", viewModel.formState.order.challanNumber)
    }

    @Test
    fun `challan khaali ya wapas same karne par phir se follow karta hai`() {

        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("DC-77"))
        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("INV-101"))
        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-102"))

        assertEquals("INV-102", viewModel.formState.order.challanNumber)

        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged(""))
        viewModel.onEvent(InvoiceFormEvent.InvoiceNumberChanged("INV-103"))

        assertEquals("INV-103", viewModel.formState.order.challanNumber)
    }

    @Test
    fun `challan ka change invoice ko affect nahi karta`() {

        viewModel.onEvent(InvoiceFormEvent.ChallanNumberChanged("DC-01"))
        viewModel.onEvent(InvoiceFormEvent.ChallanDateChanged("1/9/2026"))

        assertEquals("", viewModel.formState.order.invoiceNumber)
        assertEquals("", viewModel.formState.order.invoiceDate)
    }
}
