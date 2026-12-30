package com.example.jmd.features.poscan.ocr

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.OcrWord
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Google ML Kit with the model bundled in the app: free and offline. Images and
 * recognised text stay on the phone; the library itself may send Google
 * anonymous usage and performance metrics.
 */
@Singleton
class MlKitOcrEngine @Inject constructor() : OcrEngine {

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override suspend fun recognize(bitmap: Bitmap, pageNumber: Int): OcrResult {

        val text = suspendCancellableCoroutine { continuation ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resumeWithException(it) }
        }

        val lines = text.textBlocks.flatMap { it.lines }

        return OcrResult(
            page = OcrPage(pageNumber, lines.map(::toWords).filter { it.isNotEmpty() }),
            angle = lines.filter { it.elements.size > 1 }.map { it.angle }.sorted()
                .let { if (it.isEmpty()) 0f else it[it.size / 2] }
        )
    }

    private fun toWords(line: Text.Line): List<OcrWord> = line.elements.mapNotNull { element ->
        element.boundingBox?.let { box ->
            OcrWord(
                text = element.text,
                box = OcrBox(box.left.toFloat(), box.top.toFloat(), box.right.toFloat(), box.bottom.toFloat()),
                confidence = element.confidence
            )
        }
    }
}
