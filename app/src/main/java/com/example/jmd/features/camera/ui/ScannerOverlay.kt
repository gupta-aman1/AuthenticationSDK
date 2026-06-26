package com.example.jmd.features.camera.ui


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PaintingStyle.Companion.Stroke
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.jmd.features.camera.model.ScanQuality
import androidx.compose.ui.graphics.Path
import org.opencv.core.Point

@Composable
fun ScannerOverlay(quality: ScanQuality) {

    Canvas(modifier = Modifier.fillMaxSize()) {

        val corners = quality.corners ?: return@Canvas
        if (corners.size != 4) return@Canvas

        val imgW = if (quality.imageWidth > 0) quality.imageWidth.toFloat() else 1f
        val imgH = if (quality.imageHeight > 0) quality.imageHeight.toFloat() else 1f

        val scaleX = size.width / imgW
        val scaleY = size.height / imgH

        val path = Path().apply {
            moveTo(corners[0].x * scaleX, corners[0].y * scaleY)
            lineTo(corners[1].x * scaleX, corners[1].y * scaleY)
            lineTo(corners[2].x * scaleX, corners[2].y * scaleY)
            lineTo(corners[3].x * scaleX, corners[3].y * scaleY)
            close()
        }

        drawPath(
            path = path,
            color = if (quality.isReady()) Color.Green else Color.Red,
            style = Stroke(width = 6f)
        )
    }
}