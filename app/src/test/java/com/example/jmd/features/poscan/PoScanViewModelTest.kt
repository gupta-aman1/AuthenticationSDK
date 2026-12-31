package com.example.jmd.features.poscan

import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.UiText
import com.example.core.network.ApiResult
import com.example.core.states.StateRepository
import com.example.jmd.MainDispatcherRule
import com.example.jmd.R
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.doubles.inEnglish
import com.example.jmd.features.invoice.data.repository.InvoiceRepositoryImpl
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.utils.JsonParser
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.imaging.ImportException
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.location.PinCodeStateFinder
import com.example.jmd.features.poscan.location.StateLookup
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.PoReader
import com.example.jmd.features.poscan.ocr.Reading
import com.example.jmd.features.poscan.presentation.BuyerLink
import com.example.jmd.features.poscan.presentation.PoReview
import com.example.jmd.features.poscan.presentation.PoReviewMapper
import com.example.jmd.features.poscan.presentation.PoScanState
import com.example.jmd.features.poscan.presentation.PoScanViewModel
import com.example.jmd.features.poscan.presentation.ReviewParty
import com.example.jmd.features.poscan.presentation.ScanStage
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PoScanViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(UnconfinedTestDispatcher())

    @get:Rule
    val folder = TemporaryFolder()

    private val files = mockk<ScanFileStore>(relaxed = true)
    private val images = mockk<PageImageProcessor>()
    private val reader = mockk<PageReader>()
    private val invoices = mockk<InvoiceRepository>()
    private val stateFinder = mockk<PinCodeStateFinder>()

    private lateinit var viewModel: PoScanViewModel

    @Before
    fun setUp() {
        every { files.newFile(any()) } answers { folder.newFile() }
        every { images.process(any(), any(), any()) } returns emptyList()
        coEvery { reader.read(any(), any(), any(), any()) } returns OcrFixtures.railwayPage()
        coEvery { invoices.searchCustomersByName(any()) } returns emptyList()
        coEvery { invoices.searchCustomersByGstin(any()) } returns emptyList()
        coEvery { invoices.getInvoiceNumbersByPo(any()) } returns emptyList()
        coEvery { stateFinder.find(any()) } returns StateLookup.NotFound
        viewModel = PoScanViewModel(files, images, PoReader(reader, OcrFixtures.extractor), invoices, stateFinder, StateRepository())
    }

    private suspend fun waitFor(condition: (PoScanState) -> Boolean) =
        withTimeout(10_000) { viewModel.state.first(condition) }

    private suspend fun message() = withTimeout(10_000) { viewModel.messages.first() }.inEnglish()

    private suspend fun capturePage() {
        viewModel.onCaptured(folder.newFile())
        waitFor { it.canProcess }
    }

    @Test
    fun `a captured page is read and shown for review`() = runBlocking<Unit> {
        capturePage()
        viewModel.process()

        val review = waitFor { it.stage == ScanStage.REVIEW }.review!!
        assertThat(review.poNumber.value).isEqualTo("53255358100368")
    }

    @Test
    fun `repeated taps read the PO only once`() = runBlocking<Unit> {
        val result = CompletableDeferred<OcrPage>()
        coEvery { reader.read(any(), any(), any(), any()) } coAnswers { result.await() }
        capturePage()

        repeat(3) { viewModel.process() }
        result.complete(OcrFixtures.railwayPage())
        waitFor { it.stage == ScanStage.REVIEW }

        coVerify(exactly = 1) { reader.read(any(), any(), any(), Reading.CLEANED) }
    }

    @Test
    fun `cancelling returns to the pages and allows another try`() = runBlocking<Unit> {
        coEvery { reader.read(any(), any(), any(), any()) } coAnswers { CompletableDeferred<OcrPage>().await() }
        capturePage()
        viewModel.process()
        viewModel.cancelProcessing()

        assertThat(viewModel.state.value.stage).isEqualTo(ScanStage.PAGES)
        assertThat(viewModel.state.value.pages).hasSize(1)
    }

    @Test
    fun `an OCR failure keeps the pages and explains what happened`() = runBlocking<Unit> {
        coEvery { reader.read(any(), any(), any(), any()) } throws IOException("engine unavailable")
        capturePage()
        viewModel.process()

        assertThat(message()).isEqualTo("The PO could not be read. Please try again.")
        assertThat(waitFor { it.stage == ScanStage.PAGES }.pages).hasSize(1)
    }

    @Test
    fun `a page without text asks for a new photo`() = runBlocking<Unit> {
        coEvery { reader.read(any(), any(), any(), any()) } returns OcrPage(1, emptyList())
        capturePage()
        viewModel.process()

        assertThat(message()).contains("No text was found")
    }

    @Test
    fun `a blurry page is kept with a specific warning`() = runBlocking<Unit> {
        every { images.process(any(), any(), any()) } returns listOf(ScanIssue.BLURRY)
        capturePage()

        assertThat(viewModel.state.value.pages.single().issues).containsExactly(ScanIssue.BLURRY)
        assertThat(message()).isEqualTo(UiText(ScanIssue.BLURRY.message).inEnglish())
    }

    @Test
    fun `a damaged PDF shows its own message`() = runBlocking<Unit> {
        every { files.import(any(), any()) } throws ImportException(UiText(R.string.scan_error_pdf_damaged))

        viewModel.onFilesChosen(listOf(Uri.parse("content://po")))

        assertThat(message()).isEqualTo("This PDF is damaged and could not be read.")
        assertThat(waitFor { !it.isImporting }.stage).isEqualTo(ScanStage.CAMERA)
    }

    @Test
    fun `every page of a PDF is read in order`() = runBlocking<Unit> {
        every { files.import(any(), any()) } returns List(3) { folder.newFile() }

        viewModel.onFilesChosen(listOf(Uri.parse("content://po")))
        waitFor { it.pages.size == 3 && it.canProcess }
        viewModel.process()
        waitFor { it.stage == ScanStage.REVIEW }

        coVerify(exactly = 1) { reader.read(any(), any(), 1, Reading.CLEANED) }
        coVerify(exactly = 1) { reader.read(any(), any(), 3, Reading.CLEANED) }
    }

    @Test
    fun `a page that is hard to read asks for a new photo on the review screen`() = runBlocking<Unit> {
        val faint = OcrFixtures.railwayPage().let { page ->
            page.copy(lines = page.lines.map { line -> line.map { it.copy(confidence = 0.4f) } })
        }
        coEvery { reader.read(any(), any(), any(), any()) } returns faint
        capturePage()
        viewModel.process()

        val review = waitFor { it.stage == ScanStage.REVIEW }.review!!
        assertThat(review.warnings.first().inEnglish()).contains("Page 1 is hard to read")
        assertThat(review.buyer.name.needsReview).isTrue()
    }

    @Test
    fun `only customers of the same organisation are suggested`() = runBlocking<Unit> {
        fun customer(name: String, address: String) = CustomerSuggestion(1, name, "", address, "", "09", "Uttar Pradesh")
        val same = customer("AMM", "North Central Railway, Kanpur")
        val older = customer("North Central Railway", "Kanpur")
        coEvery { invoices.searchCustomersByName("AMM") } returns listOf(same, customer("AMM", "Western Railway"))
        coEvery { invoices.searchCustomersByName("NORTH CENTRAL RAILWAY") } returns listOf(older)
        capturePage()
        viewModel.process()

        val review = waitFor { it.stage == ScanStage.REVIEW }.review!!
        assertThat(review.customerMatches).containsExactly(same, older).inOrder()
    }

    @Test
    fun `an already invoiced PO asks before continuing`() = runBlocking<Unit> {
        coEvery { invoices.getInvoiceNumbersByPo("53255358100368") } returns listOf("INV-9")
        capturePage()
        viewModel.process()
        waitFor { it.stage == ScanStage.REVIEW }
        viewModel.updateReview { it.copy(buyer = it.buyer.copy(state = viewModel.states.first())) }

        var asked = false
        var continued = false
        viewModel.confirm(onDuplicate = { asked = true }, onReady = { continued = true })

        assertThat(asked).isTrue()
        assertThat(continued).isFalse()
        assertThat(viewModel.state.value.review!!.existingInvoices).containsExactly("INV-9")
    }

    // ── State of the buyer's PIN code ───────────────────────────────

    private val uttarPradesh get() = viewModel.states.first { it.stateCode == "09" }
    private val kanpur get() = StateLookup.Found(uttarPradesh)

    private fun enterPin(pin: String) =
        viewModel.updateReview { it.copy(buyer = it.buyer.copy(pin = it.buyer.pin.edit(pin))) }

    private fun selectState(code: String) = viewModel.updateReview { review ->
        val chosen = viewModel.states.first { it.stateCode == code }
        review.copy(buyer = review.buyer.copy(state = chosen, isStateFromPin = false, stateNote = null))
    }

    private suspend fun scan(): PoReview {
        capturePage()
        viewModel.process()
        return waitFor { it.stage == ScanStage.REVIEW }.review!!
    }

    private val buyer get() = viewModel.state.value.review!!.buyer

    /** The lookup starts just after the review opens. */
    private suspend fun waitForNote(text: String) =
        waitFor { it.stage == ScanStage.REVIEW && it.review?.buyer?.stateNote?.inEnglish().orEmpty().contains(text) }

    @Test
    fun `the state of the PIN code is selected and the address stays the same`() = runBlocking<Unit> {
        coEvery { stateFinder.find("208004") } returns kanpur
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isSameInstanceAs(uttarPradesh)
        assertThat(buyer.address.value).isEqualTo("NORTH CENTRAL RAILWAY, KANPUR")
        assertThat(viewModel.state.value.review!!.consignee.state).isNull()
    }

    /** The railway PO with one line of its "From" section printed differently. */
    private fun printing(line: String, instead: String) {
        val page = OcrFixtures.railwayPage()
        val index = page.lines.indexOfFirst { words -> words.joinToString(" ") { it.text } == line }
        val start = page.lines[index].first().box
        val changed = OcrFixtures.page(OcrFixtures.Line(start.left, start.centerY, instead)).lines.single()
        coEvery { reader.read(any(), any(), any(), any()) } returns
                page.copy(lines = page.lines.toMutableList().also { it[index] = changed })
    }

    @Test
    fun `a PIN code with letters for digits is repaired before the lookup`() = runBlocking<Unit> {
        printing("208004", "ZOBOO4")
        coEvery { stateFinder.find("208004") } returns kanpur
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isEqualTo(uttarPradesh)
        assertThat(buyer.address.value).isEqualTo("NORTH CENTRAL RAILWAY, KANPUR")
    }

    @Test
    fun `the lookup is asked even when the From section names a state`() = runBlocking<Unit> {
        printing("Kanpur", "Kanpur, Bihar")
        coEvery { stateFinder.find("208004") } returns kanpur
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `the lookup is asked even when the From section has a GSTIN`() = runBlocking<Unit> {
        printing("Website: https://www.ireps.gov.in/", "GSTIN: 27AAAGM0289C1ZL")
        coEvery { stateFinder.find("208004") } returns kanpur
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `the printed state is used only when the lookup fails`() = runBlocking<Unit> {
        printing("Kanpur", "Kanpur, Bihar")
        coEvery { stateFinder.find("208004") } returns StateLookup.Unavailable
        scan()

        assertThat(waitFor { it.review?.buyer?.state != null }.review!!.buyer.state?.stateName).isEqualTo("Bihar")
        coVerify(exactly = 1) { stateFinder.find("208004") }
    }

    @Test
    fun `the review opens while the state is still being looked up`() = runBlocking<Unit> {
        val answer = CompletableDeferred<StateLookup>()
        coEvery { stateFinder.find(any()) } coAnswers { answer.await() }

        assertThat(scan().poNumber.value).isEqualTo("53255358100368")
        waitForNote("Finding the state")

        answer.complete(kanpur)
        assertThat(waitFor { it.review?.buyer?.state != null }.review!!.buyer.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `a failed lookup leaves the state to the user`() = runBlocking<Unit> {
        coEvery { stateFinder.find(any()) } returns StateLookup.NotFound
        scan()
        waitForNote("No state was found for PIN 208004")
        assertThat(buyer.state).isNull()

        coEvery { stateFinder.find(any()) } returns StateLookup.Unavailable
        viewModel.process()
        waitForNote("could not be looked up")
        assertThat(buyer.state).isNull()

        // Missing details no longer stop here; the invoice form asks for them.
        var continued = false
        viewModel.confirm(onDuplicate = {}, onReady = { continued = true })
        assertThat(continued).isTrue()
    }

    /** The buyer after the user did something while the state was still being looked up. */
    private suspend fun buyerAfterLateAnswer(action: () -> Unit): ReviewParty {
        val answer = CompletableDeferred<StateLookup>()
        val asked = CompletableDeferred<Unit>()
        coEvery { stateFinder.find(any()) } coAnswers { asked.complete(Unit); answer.await() }
        viewModel.process()
        asked.await()
        // Tests run on several threads: lets the ViewModel finish starting the lookup.
        delay(100)

        action()
        answer.complete(kanpur)
        delay(100)
        return buyer
    }

    @Test
    fun `a late answer never replaces what the user did`() = runBlocking<Unit> {
        scan()
        val bihar = viewModel.states.first { it.stateName == "Bihar" }

        val selected = buyerAfterLateAnswer { viewModel.updateReview { it.copy(buyer = it.buyer.copy(state = bihar)) } }
        assertThat(selected.state).isEqualTo(bihar)

        val corrected = buyerAfterLateAnswer { enterPin("20800") }
        assertThat(corrected.state).isNull()

        val saved = buyerAfterLateAnswer { viewModel.useCustomer(CustomerSuggestion(1, "AMM", "", "KANPUR", "", "", "")) }
        assertThat(saved.state).isNull()

        assertThat(buyerAfterLateAnswer {}.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `a faintly printed PIN code still selects the state`() = runBlocking<Unit> {
        val faint = OcrFixtures.railwayPage().let { page ->
            page.copy(lines = page.lines.map { line -> line.map { it.copy(confidence = 0.4f) } })
        }
        coEvery { reader.read(any(), any(), any(), any()) } returns faint
        coEvery { stateFinder.find("208004") } returns kanpur
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `a missing or incomplete PIN code sends no request`() = runBlocking<Unit> {
        val withoutPin = OcrFixtures.railwayPage().let { page ->
            page.copy(lines = page.lines.filterNot { line -> line.any { it.text == "208004" } })
        }
        coEvery { reader.read(any(), any(), any(), any()) } returns withoutPin
        scan()

        // The supplier's own PIN code, 208003, must not be used.
        assertThat(buyer.pin.value).isEmpty()
        listOf("2", "20800", "008004", "2080045").forEach(::enterPin)
        coVerify(exactly = 0) { stateFinder.find(any()) }
        assertThat(buyer.state).isNull()
        assertThat(buyer.stateNote?.inEnglish()).contains("PIN code on the PO is not clear")
    }

    @Test
    fun `changing the PIN code replaces only a state that came from it`() = runBlocking<Unit> {
        val rajasthan = viewModel.states.first { it.stateName == "Rajasthan" }
        coEvery { stateFinder.find("208004") } returns kanpur
        coEvery { stateFinder.find("302006") } returns StateLookup.Found(rajasthan)
        scan()
        waitForNote("Selected from PIN 208004")
        delay(100)

        enterPin("30200")
        assertThat(buyer.state).isNull()

        viewModel.updateReview { it.copy(buyer = it.buyer.copy(address = it.buyer.address.edit("WESTERN RAILWAY, JAIPUR"))) }
        enterPin("302006")
        assertThat(buyer.state).isEqualTo(rajasthan)

        selectState("27")
        enterPin("208004")
        assertThat(buyer.state?.stateCode).isEqualTo("27")
    }

    @Test
    fun `the state follows the PIN code whatever city the address names`() = runBlocking<Unit> {
        val rajasthan = viewModel.states.first { it.stateName == "Rajasthan" }
        coEvery { stateFinder.find(any()) } returns StateLookup.Found(rajasthan)
        scan()
        waitForNote("Selected from PIN 208004")

        assertThat(buyer.state).isEqualTo(rajasthan)
        assertThat(buyer.address.value).isEqualTo("NORTH CENTRAL RAILWAY, KANPUR")
    }

    @Test
    fun `moving through the invoice steps makes no new request and the state is saved`() = runBlocking<Unit> {
        coEvery { stateFinder.find(any()) } returns kanpur
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val repository = InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())
        val form = InvoiceViewModel(StateRepository(), repository)

        scan()
        waitForNote("Selected from PIN")
        form.prefillFromPo(PoReviewMapper.toPrefill(viewModel.state.value.review!!))
        repeat(2) {
            form.nextStep()
            form.previousStep()
        }
        val id = (repository.createInvoice(form.formState) as ApiResult.Success).data.toInt()
        val saved = repository.getInvoiceById(id)!!.customer!!
        database.close()

        assertThat(saved.stateId).isEqualTo("09")
        assertThat(saved.stateName).isEqualTo("Uttar Pradesh")
        assertThat(saved.address).isEqualTo("NORTH CENTRAL RAILWAY, KANPUR")
        coVerify(exactly = 1) { stateFinder.find(any()) }
    }

    // ── "Set as Buyer" boxes ────────────────────────────────────────

    private val bihar get() = viewModel.states.first { it.stateName == "Bihar" }

    private val consignee get() = viewModel.state.value.review!!.consignee

    @Test
    fun `a state found after ticking also reaches the consignee`() = runBlocking<Unit> {
        scan()
        val found = buyerAfterLateAnswer { viewModel.setBuyerLink(BuyerLink.STATE, true) }

        assertThat(found.state).isEqualTo(uttarPradesh)
        assertThat(consignee.state).isEqualTo(uttarPradesh)
        assertThat(viewModel.state.value.review!!.buyerLinks.keys).containsExactly(BuyerLink.STATE)

        viewModel.setBuyerLink(BuyerLink.STATE, false)
        assertThat(consignee.state).isNull()
        assertThat(buyer.state).isEqualTo(uttarPradesh)
    }

    @Test
    fun `choosing a saved customer updates the ticked consignee fields`() = runBlocking<Unit> {
        scan()
        viewModel.setBuyerLink(BuyerLink.ADDRESS, true)
        viewModel.useCustomer(CustomerSuggestion(1, "AMM", "", "PATNA", "", "10", "Bihar"))

        assertThat(consignee.address.value).isEqualTo("PATNA")
        assertThat(consignee.state).isNull()
        assertThat(viewModel.state.value.review!!.buyerLinks.keys).containsExactly(BuyerLink.ADDRESS)
    }

    @Test
    fun `ticked values are saved for the consignee`() = runBlocking<Unit> {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val repository = InvoiceRepositoryImpl(mockk(), mockk(), database.invoiceDao(), JsonParser())
        val form = InvoiceViewModel(StateRepository(), repository)

        scan()
        viewModel.updateReview {
            it.copy(buyer = it.buyer.run { copy(gstin = gstin.edit("10ABCDE1234F1Z5"), address = address.edit("PATNA"), state = bihar) })
        }
        BuyerLink.entries.forEach { viewModel.setBuyerLink(it, true) }
        form.prefillFromPo(PoReviewMapper.toPrefill(viewModel.state.value.review!!))
        val id = (repository.createInvoice(form.formState) as ApiResult.Success).data.toInt()
        val saved = repository.getInvoiceById(id)!!
        database.close()

        val consignee = saved.consignee!!
        assertThat(listOf(consignee.gstin, consignee.address, consignee.stateId))
            .containsExactly("10ABCDE1234F1Z5", "PATNA", bihar.stateCode).inOrder()
        assertThat(saved.customer!!.stateId).isEqualTo(bihar.stateCode)
    }
}
