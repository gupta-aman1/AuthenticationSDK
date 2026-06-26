package com.example.jmd.features.camera.ocr

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class OcrProcessor {

    private val recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun process(bitmap: Bitmap, onResult: (String) -> Unit) {

        val image = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(image)
            .addOnSuccessListener {
                Log.d("OCR", "SUCCESS ✅")
                onResult(it.text)
            }
            .addOnFailureListener {
                Log.e("OCR", "FAILED ❌", it)
                onResult("")
            }
    }
}