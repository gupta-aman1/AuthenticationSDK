package com.example.jmd.features.poscan.ocr

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import jakarta.inject.Inject
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/** Reads one page, falling back to the original or a high-contrast copy when the result is weak. */
class PageReader @Inject constructor(
    private val engine: OcrEngine,
    private val images: PageImageProcessor
) {

    suspend fun read(original: File, processed: File, pageNumber: Int): OcrPage {

        val attempts = mutableListOf(recognize(images.load(processed), pageNumber))
        if (attempts.last().isGood()) return attempts.last()

        attempts += recognize(images.load(original), pageNumber)
        if (attempts.last().isGood()) return attempts.last()

        val page = images.load(processed)
        val contrast = try {
            images.blackAndWhite(page)
        } finally {
            page.recycle()
        }
        attempts += recognize(contrast, pageNumber)

        // Total confidence favours versions that read more words, not just a few clear ones.
        return attempts.maxBy { page -> page.words.sumOf { it.confidence.toDouble() } }
    }

    /**
     * Takes ownership of [bitmap]. It is recycled only after recognition has
     * finished: on a timeout or cancel the engine may still be reading it, so
     * it is then left for the garbage collector.
     */
    private suspend fun recognize(bitmap: Bitmap, pageNumber: Int): OcrPage {

        val first = withTimeout(OCR_TIMEOUT_MS) { engine.recognize(bitmap, pageNumber) }

        if (abs(first.angle) < MIN_SKEW) {
            bitmap.recycle()
            return first.page
        }

        val upright = images.rotate(bitmap, -first.angle)
        if (upright !== bitmap) bitmap.recycle()

        val second = withTimeout(OCR_TIMEOUT_MS) { engine.recognize(upright, pageNumber) }
        upright.recycle()

        return if (second.page.words.size >= first.page.words.size * 0.8) second.page else first.page
    }

    private fun OcrPage.isGood() = words.size >= MIN_WORDS && meanConfidence >= GOOD_CONFIDENCE

    companion object {
        private const val OCR_TIMEOUT_MS = 30_000L
        private const val MIN_SKEW = 1f
        private const val MIN_WORDS = 15
        private const val GOOD_CONFIDENCE = 0.75f

        fun isReadable(page: OcrPage) = page.words.size >= MIN_WORDS && page.meanConfidence >= 0.55f

        fun percent(confidence: Float) = (confidence * 100).roundToInt()
    }
}
