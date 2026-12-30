package com.example.jmd.features.poscan.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import java.io.File
import java.util.concurrent.Executors

/** Owns the camera for as long as the scanner is visible. Call [release] when leaving. */
class DocumentCamera(private val context: Context, onFrame: (LiveFrame) -> Unit) {

    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)

    private val analyzer = LiveFrameAnalyzer { frame -> mainExecutor.execute { onFrame(frame) } }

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
        val point = view.meteringPointFactory.createPoint(x, y)
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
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
        val FOUR_BY_THREE = AspectRatioStrategy(
            AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO
        )
    }
}
