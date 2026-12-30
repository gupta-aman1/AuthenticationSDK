package com.example.jmd.features.language

import android.app.Application
import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.LanguageDataStore
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.core.localization.label
import com.example.core.states.StateRepository
import com.example.core.ui.components.DateField
import com.example.jmd.R
import com.example.jmd.doubles.FakeInvoiceRepository
import com.example.jmd.doubles.inEnglish
import com.example.jmd.doubles.shownIn
import com.example.jmd.features.dash.DashboardScreen
import com.example.jmd.features.dash.DashboardViewModel
import com.example.jmd.features.invoice.ChallanHtmlGenerator
import com.example.jmd.features.invoice.GuaranteeHtmlGenerator
import com.example.jmd.features.invoice.InvoiceHtmlGenerator
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.domain.repository.usecases.GetInvoicesUseCase
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.export.DocumentPdfExporter
import com.example.jmd.features.invoice.export.ExportDocument
import com.example.jmd.features.invoice.presentation.create_bill.InvoiceHtmlPreviewScreen
import com.example.jmd.features.invoice.presentation.create_bill.screen.InvoiceScreen
import com.example.jmd.features.invoice.presentation.view_bill.ViewBillListScreen
import com.example.jmd.features.invoice.presentation.view_bill.ViewBillListViewModel
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.ui.theme.JmdTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h740dp-xhdpi")
class LanguageSwitchTest {

    @get:Rule
    val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val devanagari = Regex("[\u0900-\u097F]")

    private var language by mutableStateOf(AppLanguage.ENGLISH)

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        JmdTheme { LocalizedContent(language, onLanguageSelected = { language = it }, content = content) }
    }

    private fun select(menu: String, name: String) {
        compose.onNodeWithContentDescription(menu, useUnmergedTree = true).performClick()
        compose.onNodeWithText(name).performClick()
        compose.waitForIdle()
    }

    // ── Selection ───────────────────────────────────────────────

    @Test
    fun `English is used until Hindi is selected, and the choice is remembered`() = runBlocking {
        val store = LanguageDataStore(context)
        assertThat(store.load()).isEqualTo(AppLanguage.ENGLISH)

        store.save(AppLanguage.HINDI)
        assertThat(LanguageDataStore(context).load()).isEqualTo(AppLanguage.HINDI)

        store.save(AppLanguage.ENGLISH)
        assertThat(store.load()).isEqualTo(AppLanguage.ENGLISH)
    }

    @Test
    @Config(qualifiers = "hi-w360dp-h740dp-xhdpi")
    fun `English is shown on a phone set to Hindi`() {
        show { DashboardScreen({}, {}, {}, dashboard()) }
        compose.onNodeWithText("Quick Actions").assertExists()
    }

    private fun dashboard(): DashboardViewModel {
        val repository = mockk<InvoiceRepository>()
        every { repository.getInvoices() } returns flowOf(listOf(Invoice(1, "INV-7", "1/7/2025", 1180.0)))
        return DashboardViewModel(GetInvoicesUseCase(repository))
    }

    @Test
    fun `the dashboard dropdown switches at once in both directions`() {
        show { DashboardScreen({}, {}, {}, dashboard()) }
        compose.onNodeWithText("Create Invoice").assertExists()

        select("Language", "Hindi")
        compose.onNodeWithText("इनवॉइस बनाएँ").assertExists()
        compose.onNodeWithText("Quick Actions").assertDoesNotExist()
        compose.onNodeWithText("#INV-7").assertExists()

        select("भाषा", "अंग्रेज़ी (English)")
        compose.onNodeWithText("Create Invoice").assertExists()
        compose.onNodeWithText("Quick Actions").assertExists()
    }

    // ── Invoice form ────────────────────────────────────────────

    private fun form(step: InvoiceStep): InvoiceViewModel {
        val viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())
        viewModel.addItem(InvoiceItem("MS Angle", 10.0, 100.0, "NOS", "7216"))
        while (viewModel.formState.step != step) viewModel.nextStep()
        show { InvoiceScreen(viewModel, onNavigate = { _, _ -> }) }
        return viewModel
    }

    @Test
    fun `switching keeps what was typed, saved items and half-typed ones alike`() {
        val viewModel = form(InvoiceStep.ITEMS)
        compose.onNodeWithText("Item Name").performTextInput("Pipe 40mm")
        val before = viewModel.formState

        select("Language", "Hindi")

        compose.onNodeWithText("आइटम का नाम").assertIsDisplayed()
        compose.onNodeWithText("Pipe 40mm").assertExists()
        compose.onNodeWithText("MS Angle").assertExists()
        assertThat(viewModel.formState).isEqualTo(before)
    }

    @Test
    fun `an error already on the screen follows the language, and so does its toast`() {
        val viewModel = form(InvoiceStep.ITEMS)
        compose.runOnIdle { viewModel.saveCharge() }
        compose.onNodeWithText("Select charge type").assertExists()
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo("Select charge type")

        select("Language", "Hindi")
        compose.onNodeWithText("शुल्क का प्रकार चुनें", useUnmergedTree = true).assertExists()

        compose.runOnIdle { viewModel.saveCharge() }
        compose.waitForIdle()
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo("शुल्क का प्रकार चुनें")
    }

    @Test
    fun `the missing details dialog is in Hindi`() {
        language = AppLanguage.HINDI
        form(InvoiceStep.ITEMS)
        compose.onNode(hasText("इनवॉइस बनाएँ") and hasClickAction()).performClick()

        compose.onNodeWithText("इनवॉइस के कुछ ज़रूरी विवरण बाकी हैं").assertIsDisplayed()
        compose.onNodeWithText("•  खरीदार का GSTIN").assertExists()
        compose.onNodeWithText("हाँ, ज़रूरी फ़ील्ड भरें").performClick()
        compose.onAllNodesWithText("यह ज़रूरी है").onFirst().assertExists()
    }

    @Test
    fun `a charge chosen in Hindi is stored in English`() {
        language = AppLanguage.HINDI
        val viewModel = form(InvoiceStep.ITEMS)
        compose.onNodeWithText("शुल्क का प्रकार").performScrollTo().performClick()
        compose.onNodeWithText("माल भाड़ा").performClick()

        compose.onNodeWithText("माल भाड़ा").assertExists()
        assertThat(viewModel.formState.chargeForm.type).isEqualTo("FREIGHT")
    }

    @Test
    fun `every charge type has a name in both languages`() {
        val types = context.resources.getStringArray(R.array.additional_charge_types)
        val names = context.resources.getStringArray(R.array.additional_charge_type_names)
        assertThat(names).isEqualTo(types)
    }

    @Test
    fun `every state is translated and keeps its English name for the bill`() {
        StateRepository().getStates().forEach { state ->
            val label = state.label
            assertWithMessage(state.stateName).that(label).isNotNull()
            assertThat(label!!.inEnglish()).isEqualTo(state.stateName)
            assertThat(label.shownIn(AppLanguage.HINDI)).containsMatch(devanagari.pattern)
        }
    }

    @Test
    fun `the calendar is in the selected language`() {
        language = AppLanguage.HINDI
        show { DateField(label = "x", value = "", onDateSelected = {}) }
        compose.onNodeWithText("x").performClick()
        compose.waitForIdle()

        val dialog = ShadowDialog.getLatestDialog()
        assertThat(dialog.isShowing).isTrue()
        assertThat(dialog.context.resources.configuration.locales[0].language).isEqualTo("hi")
        assertThat(texts(dialog.window!!.decorView).any(devanagari::containsMatchIn)).isTrue()
    }

    private fun texts(view: android.view.View): List<String> = when (view) {
        is android.widget.TextView -> listOf(view.text.toString())
        is android.view.ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    // ── Documents ───────────────────────────────────────────────

    private val bill = InvoiceWithFullData(
        invoice = InvoiceEntity(
            id = 1, invoiceNumber = "INV-7", invoiceDate = "1/7/2025", challanNumber = "INV-7", challanDate = "1/7/2025",
            poNumber = "4500118", poDate = "19/6/2025", transportation = "By Road", weightApprox = "250 KG",
            customerId = 1, consigneeId = 1, selectedTax = 18, subtotal = 1000.0, tax = 198.0, taxType = "CGST_SGST",
            isRoundOffEnabled = false, roundOffAmount = 0.0, total = 1298.0
        ),
        customer = CustomerEntity(1, "Ram Traders", "9876543210", "Kanpur", "09AAACJ1234A1Z9", "09", "Uttar Pradesh"),
        consignee = ConsigneeEntity(1, "Stores", "9876543210", "Patna", "", "10", "Bihar"),
        items = listOf(InvoiceItemEntity(1, 1, "MS Angle", 10.0, 100.0, "NOS", "7216")),
        charges = listOf(InvoiceChargeEntity(1, 1, "FREIGHT", 100.0))
    )

    private val types = listOf("bill", "challan", "certificate")

    /** The three documents, made the way the preview screen makes them. */
    @Composable
    private fun documents(viewModel: ViewBillListViewModel): List<String> {
        val screen = LocalContext.current
        return types.map { viewModel.generateInvoiceHtml(bill, screen, it) }
    }

    private fun billList(): ViewBillListViewModel {
        val repository = mockk<InvoiceRepository>()
        every { repository.getInvoices() } returns flowOf(emptyList())
        every { repository.getInvoiceByNumber(any()) } returns flowOf(bill)
        return ViewBillListViewModel(GetInvoicesUseCase(repository))
    }

    @Test
    fun `invoice, challan and guarantee are the same English documents in both languages`() {
        val viewModel = billList()
        val made = mutableMapOf<AppLanguage, List<String>>()
        show { made[language] = documents(viewModel) }
        compose.runOnIdle { language = AppLanguage.HINDI }
        compose.waitForIdle()

        val request = InvoiceMapper.toRequestFromDB(bill)
        val expected = listOf(
            InvoiceHtmlGenerator().generate(context, request),
            ChallanHtmlGenerator().generate(context, request),
            GuaranteeHtmlGenerator().generate(context, request)
        )
        assertThat(expected.toSet()).hasSize(3)
        assertThat(made[AppLanguage.ENGLISH]).isEqualTo(expected)
        assertThat(made[AppLanguage.HINDI]).isEqualTo(expected)
        expected.forEach { assertThat(devanagari.containsMatchIn(it)).isFalse() }
        assertThat(expected[0]).contains("FREIGHT")
        assertThat(Locale.getDefault().language).isEqualTo("en")
    }

    @Test
    fun `Download All is in Hindi but its three documents are the English ones`() {
        language = AppLanguage.HINDI
        val repository = mockk<InvoiceRepository>()
        every { repository.getInvoices() } returns flowOf(listOf(Invoice(1, "INV-7", "1/7/2025", 1298.0)))
        every { repository.getInvoiceByNumber("INV-7") } returns flowOf(bill)
        val exported = mutableListOf<ExportDocument>()
        val exporter = mockk<DocumentPdfExporter>()
        coEvery { exporter.createPdf(capture(exported)) } throws java.io.IOException("not in this test")
        val exports = DocumentExportViewModel(ApplicationProvider.getApplicationContext(), exporter)

        show {
            ViewBillListScreen(ViewBillListViewModel(GetInvoicesUseCase(repository)), { _, _ -> }, {}, {}, exports)
        }
        compose.onNodeWithText("सभी डाउनलोड करें").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("डाउनलोड नहीं हो सका: टैक्स इनवॉइस, चालान, गारंटी").assertExists()
        assertThat(exported.map { it.html }).isEqualTo(types.map { billList().generateInvoiceHtml(bill, context, it) })
        assertThat(exported.map { it.fileName })
            .containsExactly("Tax_Invoice_INV-7.pdf", "Challan_INV-7.pdf", "Guarantee_INV-7.pdf").inOrder()

        compose.onNodeWithText("फिर से कोशिश करें").performClick()
        compose.waitForIdle()
        assertThat(exported).hasSize(6)
        compose.onNodeWithText("बंद करें").performClick()
        compose.onNodeWithText("डाउनलोड पूरा नहीं हुआ").assertDoesNotExist()
    }

    private fun assertWebViewIsEnglish(type: String) {
        language = AppLanguage.HINDI
        lateinit var root: android.view.View
        show {
            root = androidx.compose.ui.platform.LocalView.current
            Column { InvoiceHtmlPreviewScreen(viewModel = billList(), invoiceId = "INV-7", type = type) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("प्रिंट करें").assertExists()
        compose.onNodeWithText("PDF डाउनलोड करें").assertExists()
        compose.onNodeWithText("PDF शेयर करें").assertExists()

        // Print, download and share send this same HTML.
        val html = shadowOf(webView(root)!!).lastLoadDataWithBaseURL.data
        assertThat(html).isEqualTo(billList().generateInvoiceHtml(bill, context, type))
        assertThat(devanagari.containsMatchIn(html)).isFalse()
    }

    private fun webView(view: android.view.View): WebView? = when (view) {
        is WebView -> view
        is android.view.ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { webView(view.getChildAt(it)) }
        else -> null
    }

    @Test
    fun `the invoice preview stays English while the app is in Hindi`() = assertWebViewIsEnglish("bill")

    @Test
    fun `the challan preview stays English while the app is in Hindi`() = assertWebViewIsEnglish("challan")

    @Test
    fun `the guarantee preview stays English while the app is in Hindi`() = assertWebViewIsEnglish("certificate")
}
