package com.example.jmd.features.camera

import android.graphics.Bitmap
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.jmd.features.camera.model.ScanQuality
import java.util.concurrent.Executors

@Composable
fun CameraPreview(
    onFrameAnalyzed: (ScanQuality) -> Unit,
    onAutoCapture: () -> Unit,
    onFrameAvailable: (Bitmap) -> Unit,
    onCameraReady: (Camera) -> Unit,
    onImageCaptureReady: (ImageCapture) -> Unit
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->

            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)

            providerFuture.addListener({

                val provider = providerFuture.get()

                val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(previewView.surfaceProvider)
                }

                val imageCapture = ImageCapture.Builder().build()
                onImageCaptureReady(imageCapture)

                val analyzer = ImageAnalysis.Builder().build().apply {
                    setAnalyzer(
                        executor,
                        FrameAnalyzer(
                            onResult = onFrameAnalyzed,
                            onAutoCapture = onAutoCapture,
                            onFrameAvailable = onFrameAvailable
                        )
                    )
                }

                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analyzer,
                    imageCapture
                )

                onCameraReady(camera)

            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }
}