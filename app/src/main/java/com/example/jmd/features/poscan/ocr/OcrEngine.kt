package com.example.jmd.features.poscan.ocr

import android.graphics.Bitmap
import com.example.jmd.features.poscan.domain.OcrPage

/** @property angle median text direction in degrees clockwise; 0 when upright */
data class OcrResult(val page: OcrPage, val angle: Float)

/** Lets the on-device engine be swapped for another without touching the rest of the scanner. */
interface OcrEngine {

    suspend fun recognize(bitmap: Bitmap, pageNumber: Int): OcrResult
}
