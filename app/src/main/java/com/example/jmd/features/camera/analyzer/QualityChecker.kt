package com.example.jmd.features.camera.analyzer

import android.graphics.Bitmap
import com.example.jmd.features.camera.model.ScanQuality

object QualityChecker {

    fun check(bitmap: Bitmap): ScanQuality {

        val small = Bitmap.createScaledBitmap(bitmap, 64, 64, false)

        val isWellLit = BrightnessChecker.isGood(small)

        // 🔥 early exit
        if (!isWellLit) {
            return ScanQuality(
                isBrightOk = false,
                isBlurOk = false,
                isEdgeOk = false,
                imageWidth = bitmap.width,     // 🔥 IMPORTANT
                imageHeight = bitmap.height    // 🔥 IMPORTANT
            )
        }

        val isSharp = !BlurDetector.isBlur(small)

        val corners = EdgeDetector.detectDocument(small)
        val hasEdges = corners != null

        return ScanQuality(
            isBrightOk = isWellLit,
            isBlurOk = isSharp,
            isEdgeOk = hasEdges,
            corners = corners,
            imageWidth = bitmap.width,     // 🔥 HERE
            imageHeight = bitmap.height    // 🔥 HERE
        )
    }
}