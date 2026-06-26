package com.example.jmd.features.camera.analyzer

import android.graphics.Bitmap

object BrightnessChecker {

    fun isGood(bitmap: Bitmap): Boolean {

        val small = Bitmap.createScaledBitmap(bitmap, 64, 64, false)

        var totalLuminance = 0.0
        val width = small.width
        val height = small.height

        for (y in 0 until height) {
            for (x in 0 until width) {

                val pixel = small.getPixel(x, y)

                val r = (pixel shr 16) and 0xff
                val g = (pixel shr 8) and 0xff
                val b = pixel and 0xff

                // luminance formula
                val luminance = 0.299 * r + 0.587 * g + 0.114 * b

                totalLuminance += luminance
            }
        }

        val avg = totalLuminance / (width * height)

        android.util.Log.d("BRIGHTNESS", "avg = $avg")

        return avg in 80.0..200.0   // 👈 tune this
    }
}