package com.example.jmd.features.camera.model

import android.graphics.PointF

data class ScanQuality(
    val corners: List<PointF>? = null,
    val imageWidth: Int = 0,     // 🔥 NEW
    val imageHeight: Int = 0,    // 🔥 NEW
    val isBlurOk: Boolean = false,
    val isBrightOk: Boolean = false,
    val isEdgeOk: Boolean = false,
    val isStable: Boolean = false
) {
    fun isReady(): Boolean {
        return isBlurOk && isBrightOk && isEdgeOk
    }
}