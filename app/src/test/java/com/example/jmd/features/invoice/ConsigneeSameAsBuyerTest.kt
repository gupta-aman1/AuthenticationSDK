package com.example.jmd.features.invoice

import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import com.example.jmd.doubles.FakeInvoiceRepository
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * "Consignee same as buyer" ka matlab: consignee fields chhup jaate hain
 * aur buyer ki value copy hoti rehti hai — chahe buyer baad me edit ho.
 */
class ConsigneeSameAsBuyerTest {

    private lateinit var viewModel: InvoiceViewModel

    @Before
    fun setUp() {
        viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())
    }

    private fun fillBuyer() {
        viewModel.onCustomerNameChange("RAM TRADERS")
        viewModel.onCustomerPhoneChange("9876543210")
        viewModel.onCustomerAddressChange("PLOT 12, INDUSTRIAL AREA")
        viewModel.onCustomerGstinChange("09AAACJ1234A1Z5")
    }

    @Test
    fun `toggle on karne par buyer ki details consignee me copy hoti hain`() {

        fillBuyer()

        viewModel.setSameAsBuyer(true)

        val consignee = viewModel.formState.customer.consigneeState

        assertTrue(viewModel.formState.customer.isSameAsBuyer)
        assertEquals("RAM TRADERS", consignee.Consgineename)
        assertEquals("9876543210", consignee.Consgineephone)
        assertEquals("PLOT 12, INDUSTRIAL AREA", consignee.Consigneeaddress)
        assertEquals("09AAACJ1234A1Z5", consignee.ConsigneeGstin)
    }

    @Test
    fun `toggle on hone ke baad buyer badle to consignee bhi update hota hai`() {

        viewModel.setSameAsBuyer(true)

        // toggle pehle on kiya, details baad me bhari
        fillBuyer()

        val consignee = viewModel.formState.customer.consigneeState

        assertEquals("RAM TRADERS", consignee.Consgineename)
        assertEquals("9876543210", consignee.Consgineephone)
        assertEquals("PLOT 12, INDUSTRIAL AREA", consignee.Consigneeaddress)
        assertEquals("09AAACJ1234A1Z5", consignee.ConsigneeGstin)
    }

    @Test
    fun `state select karne par consignee ka state bhi wahi ho jata hai`() {

        val up = StateModel("Uttar Pradesh", "09")

        viewModel.setSameAsBuyer(true)
        viewModel.onCustomerStateSelected(up)

        assertEquals(up, viewModel.formState.customer.consigneeState.Consigneestate)
    }

    @Test
    fun `toggle off ho to buyer ke changes consignee me nahi jaate`() {

        fillBuyer()

        // default off hai — consignee khaali rehna chahiye
        val consignee = viewModel.formState.customer.consigneeState

        assertFalse(viewModel.formState.customer.isSameAsBuyer)
        assertEquals("", consignee.Consgineename)
        assertEquals("", consignee.ConsigneeGstin)
    }

    @Test
    fun `same as buyer par consignee validation skip hoti hai`() {

        fillBuyer()
        viewModel.setSameAsBuyer(true)

        // consignee khud nahi bhara, phir bhi valid — kyunki copy ho chuka hai
        assertTrue(viewModel.validateConsignee())
    }

    @Test
    fun `alag consignee chuna ho to khaali fields par validation fail hoti hai`() {

        fillBuyer()
        viewModel.setSameAsBuyer(false)

        assertFalse(viewModel.validateConsignee())
    }
}
