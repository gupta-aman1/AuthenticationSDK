package com.example.jmd.features.camera.ui

import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import androidx.camera.core.Camera
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jmd.features.camera.CameraPreview
import com.example.jmd.features.camera.ImageCaptureManager
import com.example.jmd.features.camera.model.ScanQuality
import com.example.jmd.features.camera.utils.DocumentCropper
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.*


@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScannerScreen() {

    val context = LocalContext.current
    val vm: ScannerViewModel = viewModel()
    val captureManager = remember { ImageCaptureManager(context) }

    var quality by remember { mutableStateOf(ScanQuality()) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }

    var stableCorners by remember { mutableStateOf<List<PointF>?>(null) }

    // 🔥 AUTO CAPTURE TOGGLE
    var isAutoCaptureEnabled by remember { mutableStateOf(false) }

    val permissionState = rememberPermissionState(
        android.Manifest.permission.CAMERA
    )

    LaunchedEffect(Unit) {
        permissionState.launchPermissionRequest()
    }

    if (permissionState.status.isGranted) {

        Box(Modifier.fillMaxSize()) {

            CameraPreview(

                onFrameAnalyzed = { q ->
                    quality = q

                    // 🔥 ADD LOG HERE
                    Log.d(
                        "OVERLAY",
                        "corners=${q.corners}, w=${q.imageWidth}, h=${q.imageHeight}"
                    )
                    if (q.corners != null) {
                        stableCorners = if (stableCorners == null) {
                            q.corners
                        } else {
                            smoothCorners(stableCorners!!, q.corners!!)
                        }
                    }

                    val shouldOn = !q.isBrightOk
                    if (shouldOn != isTorchOn) {
                        isTorchOn = shouldOn
                        camera?.cameraControl?.enableTorch(shouldOn)
                    }
                },

                onAutoCapture = {
                    if (isAutoCaptureEnabled) {
                        captureManager.capture { bitmap ->

                            val cropped = if (stableCorners != null && stableCorners!!.size == 4) {
                                DocumentCropper.crop(bitmap, stableCorners!!)
                            } else {
                                bitmap
                            }

                            vm.processImage(cropped, false)
                        }
                    }
                },

                onFrameAvailable = {},

                onCameraReady = {
                    camera = it
                },

                onImageCaptureReady = {
                    captureManager.imageCapture = it
                }
            )

            // 🟢 Overlay
            ScannerOverlay(
                quality.copy(
                    corners = stableCorners ?: quality.corners
                )
            )

            // 🟡 Debug OCR
            Text(
                text = vm.rawOcrText,
                color = Color.Yellow,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(8.dp)
            )

            // 🔥 AUTO TOGGLE UI
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto", color = Color.White)
                Switch(
                    checked = isAutoCaptureEnabled,
                    onCheckedChange = { isAutoCaptureEnabled = it }
                )
            }

            // 🔥 MANUAL CAPTURE
            FloatingActionButton(
                onClick = {
                    captureManager.capture { bitmap ->

                        val cropped = if (stableCorners != null && stableCorners!!.size == 4) {
                            DocumentCropper.crop(bitmap, stableCorners!!)
                        } else {
                            bitmap
                        }

                        vm.processImage(cropped, true)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
            ) {
                Icon(Icons.Default.Camera, contentDescription = "Capture")
            }

            // 🔥 RESULT
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                when {
                    vm.isProcessing -> Text("Processing...", color = Color.White)
                    vm.extractedPO != null -> ResultPreview(vm.extractedPO!!)
                    else -> Text("Scan document", color = Color.White)
                }
            }
        }

    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Camera permission required")
        }
    }
}
fun smoothCorners(
    old: List<PointF>,
    new: List<PointF>,
    alpha: Float = 0.7f
): List<PointF> {
    return old.zip(new).map { (o, n) ->
        PointF(
            o.x * alpha + n.x * (1 - alpha),
            o.y * alpha + n.y * (1 - alpha)
        )
    }
}