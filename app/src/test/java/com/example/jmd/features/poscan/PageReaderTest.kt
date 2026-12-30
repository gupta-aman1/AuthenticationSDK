package com.example.jmd.features.poscan

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.ocr.OcrEngine
import com.example.jmd.features.poscan.ocr.OcrResult
import com.example.jmd.features.poscan.ocr.PageReader
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PageReaderTest {

    private val original = File("original.jpg")
    private val processed = File("processed.jpg")

    private val originalBitmap = mockk<Bitmap>(relaxed = true)
    private val processedBitmap = mockk<Bitmap>(relaxed = true)
    private val contrastBitmap = mockk<Bitmap>(relaxed = true)
    private val rotatedBitmap = mockk<Bitmap>(relaxed = true)

    private val images = mockk<PageImageProcessor> {
        every { load(original, any()) } returns originalBitmap
        every { load(processed, any()) } returns processedBitmap
        every { blackAndWhite(any()) } returns contrastBitmap
        every { rotate(any(), any()) } returns rotatedBitmap
    }

    private fun result(words: Int, confidence: Float, angle: Float = 0f) = OcrResult(
        OcrPage(1, listOf(List(words) { OcrWord("w$it", OcrBox(0f, 0f, 1f, 1f), confidence) })), angle
    )

    private fun reader(results: Map<Bitmap, OcrResult>) = PageReader(
        object : OcrEngine {
            override suspend fun recognize(bitmap: Bitmap, pageNumber: Int) = results.getValue(bitmap)
        }, images
    )

    @Test
    fun `a good first result is used without retrying`() = runTest {
        val page = reader(mapOf(processedBitmap to result(50, 0.9f))).read(original, processed, 1)

        assertThat(page.words).hasSize(50)
        verify(exactly = 0) { images.load(original, any()) }
    }

    @Test
    fun `a poor result is retried on the original and the best is kept`() = runTest {
        val page = reader(
            mapOf(
                processedBitmap to result(20, 0.5f),
                originalBitmap to result(40, 0.7f),
                contrastBitmap to result(10, 0.6f)
            )
        ).read(original, processed, 1)

        assertThat(page.words).hasSize(40)
    }

    @Test
    fun `a rotated page is turned upright and read again`() = runTest {
        val page = reader(
            mapOf(
                processedBitmap to result(30, 0.9f, angle = 90f),
                rotatedBitmap to result(60, 0.9f)
            )
        ).read(original, processed, 1)

        assertThat(page.words).hasSize(60)
        verify { images.rotate(processedBitmap, -90f) }
    }

    @Test
    fun `slow recognition times out and leaves the image in use alone`() {
        val stuck = object : OcrEngine {
            override suspend fun recognize(bitmap: Bitmap, pageNumber: Int): OcrResult = awaitCancellation()
        }

        assertThrows(TimeoutCancellationException::class.java) {
            runTest { PageReader(stuck, images).read(original, processed, 1) }
        }
        verify(exactly = 0) { processedBitmap.recycle() }
    }
}
