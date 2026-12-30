package com.example.jmd.features.poscan.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.jmd.R
import com.example.jmd.features.poscan.camera.DocumentCamera
import com.example.jmd.features.poscan.camera.LiveFrame
import com.example.jmd.features.poscan.imaging.Quad
import com.example.jmd.features.poscan.imaging.ScanIssue
import kotlinx.coroutines.CancellationException
import java.io.File

private val DetectedGreen = Color(0xFF2ECC71)
private val ProblemRed = Color(0xFFFF4D4F)

@Composable
fun CameraPane(
    pageCount: Int,
    isImporting: Boolean,
    newFile: () -> File,
    onCaptured: (File) -> Unit,
    onCaptureFailed: () -> Unit,
    onUpload: () -> Unit,
    onShowPages: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    fun isGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    var hasPermission by remember { mutableStateOf(isGranted()) }
    var wasAsked by rememberSaveable { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        wasAsked = true
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && !wasAsked) permission.launch(Manifest.permission.CAMERA)
    }

    // Permission may have been granted in system settings meanwhile.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasPermission = isGranted() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        when {
            !hasPermission -> CameraUnavailable(
                title = stringResource(R.string.scan_permission_title),
                text = stringResource(R.string.scan_permission_text),
                actionLabel = stringResource(R.string.scan_permission_allow),
                onAction = {
                    // After a permanent denial Android no longer shows the dialog.
                    if (wasAsked) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    } else {
                        permission.launch(Manifest.permission.CAMERA)
                    }
                },
                onUpload = onUpload,
                onClose = onClose
            )

            cameraFailed -> CameraUnavailable(
                title = stringResource(R.string.scan_camera_failed_title),
                text = stringResource(R.string.scan_camera_failed_text),
                actionLabel = stringResource(R.string.scan_try_again),
                onAction = { cameraFailed = false },
                onUpload = onUpload,
                onClose = onClose
            )

            else -> LiveCamera(
                pageCount, isImporting, newFile, onCaptured, onCaptureFailed,
                onUpload, onShowPages, onClose,
                onCameraFailed = { cameraFailed = true }
            )
        }
    }
}

@Composable
private fun LiveCamera(
    pageCount: Int,
    isImporting: Boolean,
    newFile: () -> File,
    onCaptured: (File) -> Unit,
    onCaptureFailed: () -> Unit,
    onUpload: () -> Unit,
    onShowPages: () -> Unit,
    onClose: () -> Unit,
    onCameraFailed: () -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current

    var frame by remember { mutableStateOf<LiveFrame?>(null) }
    var hasTorch by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var autoCapture by rememberSaveable { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }

    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
    }
    val camera = remember { DocumentCamera(context.applicationContext) { frame = it } }

    LaunchedEffect(camera) {
        try {
            camera.start(previewView, owner)
            hasTorch = camera.hasTorch
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onCameraFailed()
        }
    }

    DisposableEffect(camera) { onDispose { camera.release() } }

    // Android switches the torch off in the background; keep the button in step.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        torchOn = false
        camera.setTorch(false)
    }

    fun takePhoto() {
        if (isCapturing || isImporting) return
        isCapturing = true
        camera.takePhoto(
            target = newFile(),
            onSaved = onCaptured,
            onError = {
                isCapturing = false
                onCaptureFailed()
            }
        )
    }

    LaunchedEffect(frame) {
        if (autoCapture && frame?.isReadyToCapture == true) takePhoto()
    }

    fun toggleTorch() {
        torchOn = !torchOn
        camera.setTorch(torchOn)
    }

    Column(modifier = Modifier.fillMaxSize()) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.scan_close), tint = Color.White)
            }

            FilterChip(
                selected = autoCapture,
                onClick = { autoCapture = !autoCapture },
                label = { Text(stringResource(if (autoCapture) R.string.scan_auto_on else R.string.scan_auto_off)) },
                colors = FilterChipDefaults.filterChipColors(labelColor = Color.White)
            )

            if (hasTorch) {
                IconButton(onClick = ::toggleTorch) {
                    Icon(
                        imageVector = if (torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = stringResource(
                            if (torchOn) R.string.scan_torch_off else R.string.scan_torch_on
                        ),
                        tint = if (torchOn) Color.Yellow else Color.White
                    )
                }
            } else {
                Box(Modifier.size(48.dp))
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Same shape as the camera frame, so outline positions map directly.
            Box(modifier = Modifier.aspectRatio(frame?.aspectRatio ?: (3f / 4f))) {

                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(camera) {
                            detectTapGestures { camera.focus(previewView, it.x, it.y) }
                        }
                )

                frame?.quad?.let {
                    DocumentOutline(it, if (frame?.isAcceptable == true) DetectedGreen else ProblemRed)
                }
            }

            GuidanceBar(
                frame = frame,
                isCapturing = isCapturing,
                autoCapture = autoCapture,
                onTorch = if (hasTorch && !torchOn) ::toggleTorch else null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                TextButton(onClick = onUpload, enabled = !isImporting) {
                    if (isImporting) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = Color.White)
                    }
                    Text(stringResource(R.string.scan_upload), color = Color.White, modifier = Modifier.padding(start = 6.dp))
                }
            }

            IconButton(
                onClick = ::takePhoto,
                enabled = !isCapturing,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(Modifier.size(32.dp), color = Color.Black)
                } else {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = stringResource(R.string.scan_take_photo),
                        tint = Color.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (pageCount > 0) {
                    TextButton(onClick = onShowPages) {
                        Text(stringResource(R.string.scan_pages_count, pageCount), color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentOutline(quad: Quad, color: Color) {

    Canvas(modifier = Modifier.fillMaxSize()) {

        val points = quad.corners.map { Offset(it.x * size.width, it.y * size.height) }
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }

        drawPath(path, color.copy(alpha = 0.12f))
        drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
        points.forEach { drawCircle(color, radius = 7.dp.toPx(), center = it) }
    }
}

/** One message at a time: the most important thing to fix. */
@Composable
private fun GuidanceBar(
    frame: LiveFrame?,
    isCapturing: Boolean,
    autoCapture: Boolean,
    onTorch: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val issue = frame?.guidance

    val text = when {
        isCapturing -> stringResource(R.string.scan_guide_capturing)
        frame == null -> stringResource(R.string.scan_guide_start)
        issue != null -> stringResource(issue.message)
        !frame.isAcceptable -> stringResource(R.string.scan_guide_corners)
        autoCapture -> stringResource(R.string.scan_guide_hold)
        else -> stringResource(R.string.scan_guide_tap)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f, fill = false)
        )

        if (issue == ScanIssue.LOW_LIGHT && onTorch != null) {
            TextButton(onClick = onTorch) { Text(stringResource(R.string.scan_torch_short), color = Color.Yellow) }
        }
    }
}

@Composable
private fun CameraUnavailable(
    title: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    onUpload: () -> Unit,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {

        IconButton(onClick = onClose, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.scan_close), tint = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(text, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) { Text(actionLabel) }
            OutlinedButton(onClick = onUpload, shape = RoundedCornerShape(12.dp)) {
                Text(stringResource(R.string.scan_upload_file), color = Color.White)
            }
        }
    }
}
