package com.example.jmd.features.invoice

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.states.StateRepository
import com.example.jmd.doubles.FakeInvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.screen.InvoiceScreen
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.features.poscan.presentation.PoReview
import com.example.jmd.features.poscan.presentation.ReviewField
import com.example.jmd.features.poscan.presentation.ReviewPane
import com.example.jmd.features.poscan.presentation.ReviewParty
import com.example.jmd.ui.theme.JmdTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real screens on a small phone, without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w320dp-h568dp-xhdpi")
class MissingFieldsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val states = StateRepository().getStates()
    private val up = states.first { it.stateCode == "09" }

    private val item = InvoiceItem("MS Angle", 10.0, 100.0, "NOS", "7216")

    private var savedBill: String? = null

    /** Opens the last step of a bill and presses Generate. */
    private fun generate(
        buyerGstin: String = "09AAACJ1234A1Z9",
        consigneeAddress: String = "PATNA",
        poDate: String = "19/6/2025",
        items: List<InvoiceItem> = listOf(item),
        taxRate: Int? = 18
    ): InvoiceViewModel {

        val viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())
        viewModel.prefillFromPo(
            InvoicePrefill(
                CustomerFormState(
                    name = "AMM", address = "KANPUR", gstin = buyerGstin, state = up,
                    consigneeState = ConsigneeFormState(
                        Consgineename = "STORES", Consigneeaddress = consigneeAddress, Consigneestate = up
                    )
                ),
                OrderFormState(poNumber = "4500118", poDate = poDate), items, taxRate
            )
        )
        viewModel.nextStep()
        viewModel.nextStep()

        compose.setContent {
            JmdTheme { InvoiceScreen(viewModel, onNavigate = { id, _ -> savedBill = id }) }
        }
        compose.onNodeWithText("Generate Invoice").performClick()
        compose.waitForIdle()
        return viewModel
    }

    private fun yes() = compose.onNodeWithText("Yes, Fill Mandatory Fields").assertIsDisplayed().performClick()

    @Test
    fun `the dialog lists the fields and Yes shows the consignee address`() {
        val viewModel = generate(consigneeAddress = "", poDate = "", items = listOf(item, item.copy(hsn = "")))

        compose.onNodeWithText("Some mandatory invoice details are missing").assertIsDisplayed()
        listOf("Consignee Address", "PO Date", "Item 2 – HSN/SAC").forEach {
            compose.onNodeWithText("•  $it").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("No, Generate Invoice Anyway").assertIsDisplayed()

        yes()
        compose.onNodeWithText("Some mandatory invoice details are missing").assertDoesNotExist()
        assertThat(viewModel.formState.step).isEqualTo(InvoiceStep.CUSTOMER)
        // Far below the top of the step, so this proves the screen scrolled to it.
        compose.onNodeWithText("Consignee Address").assertIsDisplayed()
        compose.onNodeWithText("Required").assertIsDisplayed()

        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Required").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Yes marks a missing buyer GSTIN`() {
        generate(buyerGstin = "")
        compose.onNodeWithText("•  Buyer GSTIN").assertIsDisplayed()
        yes()
        compose.onNodeWithText("Customer GSTIN").assertIsDisplayed()
        compose.onNodeWithText("Required").assertIsDisplayed()
    }

    @Test
    fun `Yes explains a wrong buyer GSTIN`() {
        generate(buyerGstin = "09AAACJ")
        compose.onNodeWithText("•  Buyer GSTIN (not valid)").assertIsDisplayed()
        yes()
        compose.onNodeWithText("Not a valid 15-character GSTIN").assertIsDisplayed()
    }

    @Test
    fun `Yes opens the PO date and stops marking it once filled`() {
        val viewModel = generate(poDate = "")
        yes()

        compose.onNodeWithText("PO Date").assertIsDisplayed()
        compose.onNodeWithText("Required").assertIsDisplayed()

        compose.runOnIdle {
            viewModel.onEvent(
                InvoiceFormEvent.PoDateChanged("1/7/2025")
            )
        }
        compose.onNodeWithText("Required").assertDoesNotExist()
    }

    @Test
    fun `Yes opens the incomplete item for editing`() {
        generate(items = listOf(item, item.copy(name = "Pipe", hsn = "", unit = "")))
        yes()

        compose.onNodeWithText("Edit Item").assertIsDisplayed()
        assertThat(compose.onAllNodesWithText("Required").fetchSemanticsNodes()).hasSize(2)
        compose.onNodeWithText("Please fill: HSN/SAC, Unit").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Yes scrolls to the GST rate`() {
        generate(taxRate = null)
        yes()
        compose.onNodeWithText("GST Rate").assertIsDisplayed()
    }

    @Test
    fun `No saves the bill`() {
        generate(poDate = "")
        compose.onNodeWithText("No, Generate Invoice Anyway").performClick()
        compose.waitForIdle()
        assertThat(savedBill).isEqualTo("1")
    }

    @Test
    fun `a complete bill shows no dialog`() {
        generate()
        compose.onNodeWithText("Some mandatory invoice details are missing").assertDoesNotExist()
        assertThat(savedBill).isEqualTo("1")
    }

    @Test
    fun `the review screen hides the PIN code and copies ticked buyer fields`() {
        var review by mutableStateOf(
            PoReview(
                buyer = ReviewParty(address = ReviewField("KANPUR"), pin = ReviewField("208004"), state = up),
                consignee = ReviewParty(address = ReviewField("PATNA"), gstin = ReviewField("10CONSIGNEE"))
            )
        )
        compose.setContent {
            JmdTheme {
                Box(Modifier.fillMaxSize()) {
                    ReviewPane(
                        review = review,
                        states = states,
                        onChange = { change -> review = review.edited(change) },
                        onBuyerLinkChange = { link, isLinked -> review = review.setBuyerLink(link, isLinked) },
                        onItemChange = { _, _ -> },
                        onAddItem = {},
                        onRemoveItem = {},
                        onUseCustomer = {},
                        onConfirm = {}
                    )
                }
            }
        }

        assertThat(compose.onAllNodesWithText("PIN", substring = true).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onAllNodesWithText("208004").fetchSemanticsNodes()).isEmpty()

        val labels = listOf("Set as Buyer GSTIN", "Set as Buyer Address", "Set as Buyer State")
        labels.forEach { compose.onNodeWithText(it).performScrollTo().assertIsOff() }

        compose.onNodeWithText("Set as Buyer Address").performClick().assertIsOn()
        assertThat(review.consignee.address.value).isEqualTo("KANPUR")
        assertThat(review.consignee.state).isNull()

        compose.onNodeWithText("Set as Buyer State").performClick().assertIsOn()
        assertThat(review.consignee.state).isSameInstanceAs(up)
        assertThat(review.buyer.pin.value).isEqualTo("208004")

        compose.onNodeWithText("Set as Buyer Address").performClick().assertIsOff()
        assertThat(review.consignee.address.value).isEqualTo("PATNA")
    }
}
