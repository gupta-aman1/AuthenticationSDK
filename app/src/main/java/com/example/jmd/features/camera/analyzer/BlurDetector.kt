package com.example.jmd.features.camera.analyzer

import android.graphics.Bitmap

object BlurDetector {

    fun isBlur(bitmap: Bitmap): Boolean {

        val gray = toGrayscale(bitmap)

        val laplacian = applyLaplacian(gray)

        val variance = calculateVariance(laplacian)

        return variance < 100  // 👈 threshold tune karna padega
    }

    // 1. Convert to grayscale
    private fun toGrayscale(bitmap: Bitmap): Array<IntArray> {

        val width = bitmap.width
        val height = bitmap.height

        val gray = Array(height) { IntArray(width) }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)

                val r = (pixel shr 16) and 0xff
                val g = (pixel shr 8) and 0xff
                val b = pixel and 0xff

                gray[y][x] = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
            }
        }
        return gray
    }

    // 2. Apply Laplacian filter
    private fun applyLaplacian(gray: Array<IntArray>): Array<IntArray> {

        val height = gray.size
        val width = gray[0].size

        val output = Array(height) { IntArray(width) }

        val kernel = arrayOf(
            intArrayOf(0, 1, 0),
            intArrayOf(1, -4, 1),
            intArrayOf(0, 1, 0)
        )

        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {

                var sum = 0

                for (ky in -1..1) {
                    for (kx in -1..1) {
                        sum += gray[y + ky][x + kx] * kernel[ky + 1][kx + 1]
                    }
                }

                output[y][x] = sum
            }
        }

        return output
    }

    // 3. Variance calculation
    private fun calculateVariance(matrix: Array<IntArray>): Double {

        val values = mutableListOf<Int>()

        matrix.forEach { row ->
            values.addAll(row.toList())
        }

        val mean = values.average()

        val variance = values.map {
            (it - mean) * (it - mean)
        }.average()

        return variance
    }
}