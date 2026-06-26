package com.example.jmd.features.camera.utils

import android.graphics.Bitmap
import android.graphics.PointF
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

object DocumentCropper {

    fun crop(bitmap: Bitmap, points: List<PointF>): Bitmap {

        val src = Mat()
        Utils.bitmapToMat(bitmap, src)

        val ordered = order(points)

        val width = maxOf(
            distance(ordered[0], ordered[1]),
            distance(ordered[2], ordered[3])
        ).toInt()

        val height = maxOf(
            distance(ordered[0], ordered[3]),
            distance(ordered[1], ordered[2])
        ).toInt()

        val srcPts = MatOfPoint2f(
            Point(ordered[0].x.toDouble(), ordered[0].y.toDouble()),
            Point(ordered[1].x.toDouble(), ordered[1].y.toDouble()),
            Point(ordered[2].x.toDouble(), ordered[2].y.toDouble()),
            Point(ordered[3].x.toDouble(), ordered[3].y.toDouble())
        )

        val dstPts = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(width.toDouble(), 0.0),
            Point(width.toDouble(), height.toDouble()),
            Point(0.0, height.toDouble())
        )

        val matrix = Imgproc.getPerspectiveTransform(srcPts, dstPts)

        val warped = Mat()
        Imgproc.warpPerspective(src, warped, matrix, Size(width.toDouble(), height.toDouble()))

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(warped, result)

        return result
    }

    private fun order(p: List<PointF>): List<PointF> {
        val sorted = p.sortedBy { it.y }
        val top = sorted.take(2).sortedBy { it.x }
        val bottom = sorted.takeLast(2).sortedBy { it.x }
        return listOf(top[0], top[1], bottom[1], bottom[0])
    }

    private fun distance(a: PointF, b: PointF): Double {
        return Math.hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
    }
}