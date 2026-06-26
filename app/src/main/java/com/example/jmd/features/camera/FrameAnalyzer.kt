package com.example.jmd.features.camera

import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.jmd.features.camera.analyzer.QualityChecker
import com.example.jmd.features.camera.analyzer.StabilityDetector
import com.example.jmd.features.camera.model.ScanQuality
class FrameAnalyzer(
    private val onResult: (ScanQuality) -> Unit,
    private val onAutoCapture: () -> Unit,
    private val onFrameAvailable: (Bitmap) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastCaptureTime = 0L
    private var lastUpdateTime = 0L

    override fun analyze(image: ImageProxy) {

        val bitmap = image.toBitmap()

        onFrameAvailable(bitmap)

        val quality = QualityChecker.check(bitmap)

        Log.d("EDGE",
            "edges=${quality.isEdgeOk}, corners=${quality.corners?.size}"
        )

        val now = System.currentTimeMillis()

        if (now - lastUpdateTime > 100) {
            onResult(quality)
            lastUpdateTime = now
        }

        if (
            quality.isEdgeOk &&
            quality.isBrightOk &&
            now - lastCaptureTime > 2500
        ) {
            lastCaptureTime = now
            onAutoCapture()
        }

        image.close()
    }
}