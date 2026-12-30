package com.example.jmd.features.poscan

import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.ocr.PageFiles
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.PoReader
import com.example.jmd.features.poscan.ocr.Reading
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PoReaderTest {

    private val pages = mockk<PageReader>()
    private val files = listOf(PageFiles(File("original.jpg"), File("processed.jpg")))
    private val good = OcrFixtures.railwayPage()
    private val empty = OcrPage(1, emptyList())

    private fun returning(reading: Reading, page: OcrPage) =
        coEvery { pages.read(any(), any(), any(), reading) } returns page

    private suspend fun read() = PoReader(pages, OcrFixtures.extractor).read(files) { _, _ -> }

    @Test
    fun `a clear page is read twice and no more`() = runTest {
        returning(Reading.CLEANED, good)
        returning(Reading.SHARPENED, good)

        assertThat(read().document.fields[PoField.PO_NUMBER]?.value).isEqualTo("53255358100368")
        coVerify(exactly = 2) { pages.read(any(), any(), any(), any()) }
    }

    @Test
    fun `a poor page is tried in every version and what was found is kept`() = runTest {
        returning(Reading.CLEANED, empty)
        returning(Reading.SHARPENED, empty)
        returning(Reading.SMOOTHED, good)
        returning(Reading.ORIGINAL, empty)

        val result = read()

        assertThat(result.document.fields[PoField.TOTAL_VALUE]?.value).isEqualTo("145376")
        assertThat(result.pages.single().words).hasSize(good.words.size)
        coVerify(exactly = 4) { pages.read(any(), any(), any(), any()) }
    }

    @Test
    fun `diagnostics are off by default and never contain PO content`() = runTest {
        returning(Reading.CLEANED, good)
        returning(Reading.SHARPENED, good)

        read()
        assertThat(ShadowLog.getLogsForTag("PoScan")).isEmpty()

        ShadowLog.setLoggable("PoScan", android.util.Log.DEBUG)
        read()
        val log = ShadowLog.getLogsForTag("PoScan").joinToString("\n") { it.msg }
        assertThat(log).contains("poNumber=OK")
        listOf("53255358100368", "Arrangement", "332101240042", "7700", "KANPUR").forEach {
            assertThat(log).doesNotContain(it)
        }
    }

    @Test
    fun `a failed or slow check keeps the first reading`() = runTest {
        returning(Reading.CLEANED, good)
        coEvery { pages.read(any(), any(), any(), Reading.SHARPENED) } throws IOException("engine failed")
        assertThat(read().document.items).hasSize(1)

        coEvery { pages.read(any(), any(), any(), Reading.SHARPENED) } coAnswers {
            withTimeout(100) { awaitCancellation() }
        }
        assertThat(read().document.items).hasSize(1)
    }

    @Test
    fun `cancelling stops at once and a failed first reading is reported`() {
        returning(Reading.CLEANED, good)
        coEvery { pages.read(any(), any(), any(), Reading.SHARPENED) } throws CancellationException()
        assertThrows(CancellationException::class.java) { runTest { read() } }

        coEvery { pages.read(any(), any(), any(), Reading.CLEANED) } throws IOException("damaged")
        assertThrows(IOException::class.java) { runTest { read() } }
    }
}
