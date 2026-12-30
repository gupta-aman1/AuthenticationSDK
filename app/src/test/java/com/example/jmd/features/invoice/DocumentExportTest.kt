package com.example.jmd.features.invoice

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.export.DocumentPdfExporter
import com.example.jmd.features.invoice.export.DocumentType
import com.example.jmd.features.invoice.export.DownloadAllState
import com.example.jmd.features.invoice.export.DownloadsFolder
import com.example.jmd.features.invoice.export.ExportAction
import com.example.jmd.features.invoice.export.ExportDocument
import com.example.jmd.features.invoice.export.ExportEvent
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DocumentExportTest {

    private val document = ExportDocument(DocumentType.CHALLAN, "7", "<html></html>")
    private val pdf = File("Challan_7.pdf")
    private val exporter = mockk<DocumentPdfExporter> { every { delete(any()) } returns Unit }
    private val downloads = mockk<DownloadsFolder>()

    private fun viewModel() = DocumentExportViewModel(
        ApplicationProvider.getApplicationContext(), exporter, downloads
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `files are named after the document and its number`() {
        fun name(route: String?, number: String) = ExportDocument(DocumentType.fromRoute(route), number, "").fileName

        assertThat(name("bill", "101")).isEqualTo("Tax_Invoice_101.pdf")
        assertThat(name("challan", "101")).isEqualTo("Challan_101.pdf")
        assertThat(name("certificate", "101")).isEqualTo("Guarantee_101.pdf")
        assertThat(name("bill", " JMD/25-26:7 ")).isEqualTo("Tax_Invoice_JMD-25-26-7.pdf")
        assertThat(name("bill", "")).isEqualTo("Tax_Invoice.pdf")
    }

    @Test
    fun `a second export is ignored while one is in progress`() = runTest {
        val made = CompletableDeferred<File>()
        coEvery { exporter.createPdf(any()) } coAnswers { made.await() }
        val viewModel = viewModel()

        viewModel.share(document)
        assertThat(viewModel.running.value).isEqualTo(ExportAction.SHARE)
        viewModel.share(document)
        viewModel.download(document)
        viewModel.print { error("must not print") }

        made.complete(pdf)
        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Share(pdf))
        assertThat(viewModel.running.value).isNull()
        coVerify(exactly = 1) { exporter.createPdf(document) }
        // The receiving app still has to read it
        verify(exactly = 0) { exporter.delete(any()) }
    }

    @Test
    fun `a download tells the saved name and removes the temporary file`() = runTest {
        coEvery { exporter.createPdf(any()) } returns pdf
        coEvery { downloads.save(pdf) } returns "Challan_7 (1).pdf"
        val viewModel = viewModel()

        viewModel.download(document)

        assertThat(viewModel.events.first())
            .isEqualTo(ExportEvent.Message(UiText(R.string.pdf_downloaded, "Challan_7 (1).pdf")))
        verify { exporter.delete(pdf) }
    }

    // ── Download All ────────────────────────────────────────────

    private val all = DocumentType.entries.map { ExportDocument(it, "7", "<html>$it</html>") }

    private fun exportsWork() {
        coEvery { exporter.createPdf(any()) } coAnswers { File.createTempFile(firstArg<ExportDocument>().name, ".pdf") }
        coEvery { downloads.save(any()) } coAnswers { firstArg<File>().name }
    }

    @Test
    fun `Download All saves all three once, however often it is tapped`() = runTest {
        exportsWork()
        val loaded = CompletableDeferred<List<ExportDocument>>()
        val viewModel = viewModel()

        repeat(3) { viewModel.downloadAll { loaded.await() } }
        assertThat(viewModel.downloadAll.value).isEqualTo(DownloadAllState.Preparing)
        loaded.complete(all)

        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Message(UiText(R.string.download_all_done)))
        assertThat(viewModel.downloadAll.value).isNull()
        assertThat(viewModel.running.value).isNull()
        all.forEach { coVerify(exactly = 1) { exporter.createPdf(it) } }
        coVerify(exactly = 3) { downloads.save(any()) }
        verify(exactly = 3) { exporter.delete(any()) }
    }

    @Test
    fun `the document that failed is named and only that one is retried`() = runTest {
        exportsWork()
        coEvery { exporter.createPdf(all[1]) } throws IOException("no pages")
        val viewModel = viewModel()
        viewModel.downloadAll { all }

        val failed = viewModel.downloadAll.value as DownloadAllState.Failed
        assertThat(failed.failed).containsExactly(DocumentType.CHALLAN)
        assertThat(failed.savedNames).hasSize(2)
        assertThat(viewModel.running.value).isNull()

        exportsWork()
        viewModel.retryDownloadAll()

        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Message(UiText(R.string.download_all_done)))
        coVerify(exactly = 1) { exporter.createPdf(all[0]) }
        coVerify(exactly = 2) { exporter.createPdf(all[1]) }
        coVerify(exactly = 1) { exporter.createPdf(all[2]) }
        coVerify(exactly = 3) { downloads.save(any()) }
    }

    @Test
    fun `a PDF that was made but not saved is not made again`() = runTest {
        exportsWork()
        coEvery { downloads.save(any()) } throws IOException("disk full")
        val viewModel = viewModel()
        viewModel.downloadAll { all }
        assertThat((viewModel.downloadAll.value as DownloadAllState.Failed).failed).hasSize(3)

        coEvery { downloads.save(any()) } returns "x.pdf"
        viewModel.retryDownloadAll()

        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Message(UiText(R.string.download_all_done)))
        coVerify(exactly = 3) { exporter.createPdf(any()) }
    }

    @Test
    fun `missing documents fail and closing removes what is left`() = runTest {
        exportsWork()
        val viewModel = viewModel()
        viewModel.downloadAll { listOf(all[0], all[1].copy(html = "")) }
        assertThat((viewModel.downloadAll.value as DownloadAllState.Failed).failed)
            .containsExactly(DocumentType.CHALLAN, DocumentType.GUARANTEE)

        viewModel.closeDownloadAll()
        assertThat(viewModel.downloadAll.value).isNull()

        viewModel.downloadAll { throw IOException("database") }
        assertThat((viewModel.downloadAll.value as DownloadAllState.Failed).failed).hasSize(3)
    }

    @Test
    fun `a failure is reported and the next try is possible`() = runTest {
        coEvery { exporter.createPdf(any()) } returns pdf
        coEvery { downloads.save(pdf) } throws IOException("disk full")
        val viewModel = viewModel()

        viewModel.download(document)

        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Message(UiText(R.string.error_pdf_download)))
        verify { exporter.delete(pdf) }
        assertThat(viewModel.running.value).isNull()

        viewModel.print { onReady -> onReady(false) }
        assertThat(viewModel.events.first()).isEqualTo(ExportEvent.Message(UiText(R.string.error_print)))
        assertThat(viewModel.running.value).isNull()
    }
}
