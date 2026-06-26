package com.example.jmd.features.camera.analyzer

import android.graphics.Bitmap
import android.graphics.PointF

import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
object EdgeDetector {

    fun detectDocument(bitmap: Bitmap): List<PointF>? {

        val mat = Mat()
        Utils.bitmapToMat(bitmap, mat)

        Imgproc.cvtColor(mat, mat, Imgproc.COLOR_BGR2GRAY)

        // 🔥 NEW: adaptive threshold (game changer)
        Imgproc.adaptiveThreshold(
            mat,
            mat,
            255.0,
            Imgproc.ADAPTIVE_THRESH_MEAN_C,
            Imgproc.THRESH_BINARY,
            15,
            10.0
        )
        Imgproc.GaussianBlur(mat, mat, Size(5.0, 5.0), 0.0)

        val edges = Mat()
        Imgproc.Canny(mat, edges, 50.0, 150.0)

        val contours = mutableListOf<MatOfPoint>()
        Imgproc.findContours(edges, contours, Mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)


        val imageArea = mat.width() * mat.height()

        for (contour in contours) {

            val area = Imgproc.contourArea(contour)

            // 🔥 filter: too small / too big reject
            if (area < imageArea * 0.1 || area > imageArea * 0.9) continue

            val contour2f = MatOfPoint2f(*contour.toArray())
            val peri = Imgproc.arcLength(contour2f, true)

            val approx = MatOfPoint2f()
            Imgproc.approxPolyDP(contour2f, approx, 0.03 * peri, true)

            if (approx.total() >= 4) {

                val rect = Imgproc.minAreaRect(contour2f)
                val box = MatOfPoint2f()
                Imgproc.boxPoints(rect, box)

                return box.toArray().map {
                    PointF(it.x.toFloat(), it.y.toFloat())
                }
            }
        }

        return null
    }
}