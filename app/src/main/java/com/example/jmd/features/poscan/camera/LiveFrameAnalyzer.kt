package com.example.jmd.features.poscan.camera

import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.jmd.features.poscan.imaging.DocumentDetector
import com.example.jmd.features.poscan.imaging.GuidanceThrottle
import com.example.jmd.features.poscan.imaging.Quad
import com.example.jmd.features.poscan.imaging.QualityRules
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.imaging.StabilityTracker
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat

/**
 * @property guidance message to show, already smoothed so it does not flicker
 * @property isAcceptable every quality check passed, so the outline is green
 * @property isReadyToCapture acceptable and held still long enough for auto-capture
 */
data class LiveFrame(
    val quad: Quad?,
    val guidance: ScanIssue?,
    val isAcceptable: Boolean,
    val isReadyToCapture: Boolean,
    val aspectRatio: Float
)

/** Lightweight checks on a few frames per second. No OCR happens here. */
class LiveFrameAnalyzer(private val onFrame: (LiveFrame) -> Unit) : ImageAnalysis.Analyzer {

    /** Whether suggesting the torch makes sense: it exists and is off. */
    @Volatile
    var canUseTorch = false

    /** Reported by the camera while it searches for focus. */
    @Volatile
    var isFocusing = false

    private val detector = DocumentDetector()
    private val stability = StabilityTracker()
    private val guidance = GuidanceThrottle()
    private var lastRun = 0L

    override fun analyze(image: ImageProxy) {
        image.use {

            val now = SystemClock.elapsedRealtime()
            if (now - lastRun < FRAME_INTERVAL_MS) return
            lastRun = now

            val gray = uprightGray(it)
            try {
                val metrics = detector.analyse(gray)
                stability.add(metrics.quad)

                val issues = QualityRules.liveIssues(metrics, stability.isSteady, canUseTorch, isFocusing)
                val acceptable = metrics.quad != null && issues.none(ScanIssue::blocksCapture)

                onFrame(
                    LiveFrame(
                        quad = metrics.quad,
                        // The message lags a little behind, and must not ask for a torch that is already on.
                        guidance = guidance.update(issues.firstOrNull(), now)
                            .let { if (it == ScanIssue.LOW_LIGHT && !canUseTorch) ScanIssue.TOO_DARK else it },
                        isAcceptable = acceptable,
                        isReadyToCapture = acceptable && stability.isReady,
                        aspectRatio = gray.cols() / gray.rows().toFloat()
                    )
                )
            } finally {
                gray.release()
            }
        }
    }

    /** The Y plane of a camera frame already is the greyscale image, so no colour conversion is needed. */
    private fun uprightGray(image: ImageProxy): Mat {

        val plane = image.planes[0]
        val frame = Mat(image.height, image.width, CvType.CV_8UC1, plane.buffer, plane.rowStride.toLong())
        val upright = Mat()

        when (image.imageInfo.rotationDegrees) {
            90 -> Core.rotate(frame, upright, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(frame, upright, Core.ROTATE_180)
            270 -> Core.rotate(frame, upright, Core.ROTATE_90_COUNTERCLOCKWISE)
            else -> frame.copyTo(upright)
        }
        frame.release()

        return upright
    }

    private companion object {
        const val FRAME_INTERVAL_MS = 160L
    }
}
