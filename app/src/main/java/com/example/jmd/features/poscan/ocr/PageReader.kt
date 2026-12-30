package com.example.jmd.features.poscan.ocr

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import jakarta.inject.Inject
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/** The versions of a page that are worth reading, in the order they are tried. */
enum class Reading {
    CLEANED,

    /** Enlarged and sharpened: recovers soft and distant print. */
    SHARPENED,

    /** Averaged down: recovers print hidden in low-light noise. */
    SMOOTHED,

    /** The untouched photo, in case cropping or clean-up lost something. */
    ORIGINAL
}

/** Recognises the text on one version of a page. */
class PageReader @Inject constructor(
    private val engine: OcrEngine,
    private val images: PageImageProcessor
) {

    suspend fun read(original: File, processed: File, pageNumber: Int, reading: Reading): OcrPage {

        val bitmap = when (reading) {
            Reading.CLEANED -> images.load(processed)
            Reading.SHARPENED -> images.sharpened(processed)
            Reading.SMOOTHED -> images.smoothed(processed)
            Reading.ORIGINAL -> images.load(original)
        }

        return recognize(bitmap, pageNumber)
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

    companion object {
        private const val OCR_TIMEOUT_MS = 30_000L
        private const val MIN_SKEW = 1f
        private const val MIN_WORDS = 15

        fun isReadable(page: OcrPage) = page.words.size >= MIN_WORDS && page.meanConfidence >= 0.55f

        fun percent(confidence: Float) = (confidence * 100).roundToInt()
    }
}
