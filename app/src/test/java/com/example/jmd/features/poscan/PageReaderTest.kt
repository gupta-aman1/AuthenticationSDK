package com.example.jmd.features.poscan

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.ocr.OcrEngine
import com.example.jmd.features.poscan.ocr.OcrResult
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.Reading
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
    private val sharpenedBitmap = mockk<Bitmap>(relaxed = true)
    private val smoothedBitmap = mockk<Bitmap>(relaxed = true)
    private val rotatedBitmap = mockk<Bitmap>(relaxed = true)

    private val images = mockk<PageImageProcessor> {
        every { load(original, any()) } returns originalBitmap
        every { load(processed, any()) } returns processedBitmap
        every { sharpened(processed) } returns sharpenedBitmap
        every { smoothed(processed) } returns smoothedBitmap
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
    fun `every reading uses its own version of the page`() = runTest {
        val reader = reader(
            mapOf(
                processedBitmap to result(20, 0.9f),
                sharpenedBitmap to result(30, 0.9f),
                smoothedBitmap to result(40, 0.9f),
                originalBitmap to result(50, 0.9f)
            )
        )

        val words = Reading.entries.map { reader.read(original, processed, 1, it).words.size }

        assertThat(words).containsExactly(20, 30, 40, 50).inOrder()
        listOf(processedBitmap, sharpenedBitmap, smoothedBitmap, originalBitmap).forEach { verify { it.recycle() } }
    }

    @Test
    fun `a rotated page is turned upright and read again`() = runTest {
        val page = reader(
            mapOf(
                processedBitmap to result(30, 0.9f, angle = 90f),
                rotatedBitmap to result(60, 0.9f)
            )
        ).read(original, processed, 1, Reading.CLEANED)

        assertThat(page.words).hasSize(60)
        verify { images.rotate(processedBitmap, -90f) }
    }

    @Test
    fun `slow recognition times out and leaves the image in use alone`() {
        val stuck = object : OcrEngine {
            override suspend fun recognize(bitmap: Bitmap, pageNumber: Int): OcrResult = awaitCancellation()
        }

        assertThrows(TimeoutCancellationException::class.java) {
            runTest { PageReader(stuck, images).read(original, processed, 1, Reading.CLEANED) }
        }
        verify(exactly = 0) { processedBitmap.recycle() }
    }
}
