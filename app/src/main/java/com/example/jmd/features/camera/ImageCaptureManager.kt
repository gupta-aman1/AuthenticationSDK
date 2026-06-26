package com.example.jmd.features.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import java.io.File


// FOR HD Images
class ImageCaptureManager(private val context: Context) {

    var imageCapture: ImageCapture? = null

    fun capture(onCaptured: (Bitmap) -> Unit) {

        val imageCapture = imageCapture ?: return

        imageCapture.takePicture(
            ContextCompat.getMainExecutor(context),

            object : ImageCapture.OnImageCapturedCallback() {

                override fun onCaptureSuccess(image: ImageProxy) {

                    val bitmap = image.toBitmap() // tum already bana chuke ho

                    onCaptured(bitmap)

                    image.close()
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e("Capture", "Failed", exception)
                }
            }
        )
    }
}