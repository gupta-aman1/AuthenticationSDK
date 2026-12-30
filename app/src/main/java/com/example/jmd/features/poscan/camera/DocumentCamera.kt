package com.example.jmd.features.poscan.camera

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.SystemClock
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanIssue
import java.io.File
import java.util.concurrent.Executors

/** Owns the camera for as long as the scanner is visible. Call [release] when leaving. */
class DocumentCamera(private val context: Context, onFrame: (LiveFrame) -> Unit) {

    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)

    private val analyzer = LiveFrameAnalyzer { frame ->
        mainExecutor.execute {
            refocusIfStuck(frame)
            onFrame(frame)
        }
    }
    private var lastFocus = 0L

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var isReleased = false

    private val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(FOUR_BY_THREE)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()
        )
        .build()

    val hasTorch: Boolean get() = camera?.cameraInfo?.hasFlashUnit() == true

    suspend fun start(view: PreviewView, owner: LifecycleOwner) {

        PageImageProcessor.loadOpenCv()

        val cameras = ProcessCameraProvider.awaitInstance(context)
        // The screen may have closed while the camera service was connecting.
        if (isReleased) return
        provider = cameras

        val selector = listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA)
            .firstOrNull(cameras::hasCamera) ?: error("No camera available")

        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setAspectRatioStrategy(FOUR_BY_THREE).build()
            )
            .also(::watchFocus)
            .build()
            .also { it.surfaceProvider = view.surfaceProvider }

        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(FOUR_BY_THREE)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 960),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()
            )
            .build()
            .also { it.setAnalyzer(analysisExecutor, analyzer) }

        cameras.unbindAll()
        camera = cameras.bindToLifecycle(owner, selector, preview, analysis, capture)
        analyzer.canUseTorch = hasTorch
    }

    fun setTorch(on: Boolean) {
        if (!hasTorch) return
        camera?.cameraControl?.enableTorch(on)
        analyzer.canUseTorch = !on
    }

    /** Focuses on a tapped point; the camera otherwise focuses continuously by itself. */
    fun focus(view: PreviewView, x: Float, y: Float) {
        lastFocus = SystemClock.elapsedRealtime()
        val point = view.meteringPointFactory.createPoint(x, y)
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
    }

    /** Fixed-focus cameras never report these states, so they are simply not affected. */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun watchFocus(preview: Preview.Builder) {
        Camera2Interop.Extender(preview).setSessionCaptureCallback(
            object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult
                ) {
                    analyzer.isFocusing = result.get(CaptureResult.CONTROL_AF_STATE) in SEARCHING_FOR_FOCUS
                }
            }
        )
    }

    /** Continuous focus can settle on the desk or give up; asking again on the page usually fixes it. */
    private fun refocusIfStuck(frame: LiveFrame) {

        val isSoft = frame.guidance == ScanIssue.BLURRY || frame.guidance == ScanIssue.NOT_FOCUSED
        val now = SystemClock.elapsedRealtime()
        if (!isSoft || now - lastFocus < REFOCUS_INTERVAL_MS) return
        lastFocus = now

        val centre = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f)
        camera?.cameraControl?.startFocusAndMetering(
            FocusMeteringAction.Builder(centre, FocusMeteringAction.FLAG_AF).build()
        )
    }

    fun takePhoto(target: File, onSaved: (File) -> Unit, onError: () -> Unit) {
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(target).build(),
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) = onSaved(target)
                override fun onError(exception: ImageCaptureException) = onError()
            }
        )
    }

    fun release() {
        isReleased = true
        provider?.unbindAll()
        analysisExecutor.shutdown()
    }

    private companion object {
        const val REFOCUS_INTERVAL_MS = 4000L

        val SEARCHING_FOR_FOCUS = setOf(
            CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN,
            CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN,
            CaptureResult.CONTROL_AF_STATE_PASSIVE_UNFOCUSED,
            CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED
        )

        val FOUR_BY_THREE = AspectRatioStrategy(
            AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO
        )
    }
}
