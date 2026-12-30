package com.example.jmd.features.poscan

import android.net.Uri
import com.example.core.states.StateRepository
import com.example.jmd.MainDispatcherRule
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.imaging.ImportException
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.PoReader
import com.example.jmd.features.poscan.ocr.Reading
import com.example.jmd.features.poscan.presentation.PoScanState
import com.example.jmd.features.poscan.presentation.PoScanViewModel
import com.example.jmd.features.poscan.presentation.ScanStage
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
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

    private lateinit var viewModel: PoScanViewModel

    @Before
    fun setUp() {
        every { files.newFile(any()) } answers { folder.newFile() }
        every { images.process(any(), any(), any()) } returns emptyList()
        coEvery { reader.read(any(), any(), any(), any()) } returns OcrFixtures.railwayPage()
        coEvery { invoices.searchCustomersByName(any()) } returns emptyList()
        coEvery { invoices.getInvoiceNumbersByPo(any()) } returns emptyList()
        viewModel = PoScanViewModel(files, images, PoReader(reader, OcrFixtures.extractor), invoices, StateRepository())
    }

    private suspend fun waitFor(condition: (PoScanState) -> Boolean) =
        withTimeout(10_000) { viewModel.state.first(condition) }

    private suspend fun message() = withTimeout(10_000) { viewModel.messages.first() }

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
        assertThat(message()).isEqualTo(ScanIssue.BLURRY.message)
    }

    @Test
    fun `a damaged PDF shows its own message`() = runBlocking<Unit> {
        every { files.import(any(), any()) } throws ImportException("This PDF is damaged and could not be read.")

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
        assertThat(review.warnings.first()).contains("Page 1 is hard to read")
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
}
