package com.example.jmd.features.camera.analyzer

import android.graphics.Bitmap

object StabilityDetector {

    fun isStable(prev: Bitmap, curr: Bitmap, threshold: Double = 10.0): Boolean {

        val w = prev.width
        val h = prev.height

        if (w != curr.width || h != curr.height) return false

        var diff = 0L
        var count = 0   // 👈 important fix

        for (x in 0 until w step 10) {
            for (y in 0 until h step 10) {

                val p1 = prev.getPixel(x, y)
                val p2 = curr.getPixel(x, y)

                val r = Math.abs((p1 shr 16 and 0xff) - (p2 shr 16 and 0xff))
                val g = Math.abs((p1 shr 8 and 0xff) - (p2 shr 8 and 0xff))
                val b = Math.abs((p1 and 0xff) - (p2 and 0xff))

                diff += (r + g + b)
                count++
            }
        }

        val avgDiff = diff / count

        return avgDiff < threshold
    }
}