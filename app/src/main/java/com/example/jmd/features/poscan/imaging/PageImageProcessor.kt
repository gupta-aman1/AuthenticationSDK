package com.example.jmd.features.poscan.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import jakarta.inject.Inject
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.IOException
import kotlin.math.max

/**
 * Crops, straightens and gently cleans a page. The original file is only ever
 * read. Clean-up is kept mild because hard thresholding destroys decimal
 * points and thin table lines.
 */
class PageImageProcessor @Inject constructor() {

    private val detector = DocumentDetector()

    /** Writes the cleaned page to [output] and returns the problems found in the original. */
    fun process(original: File, output: File, crop: Boolean): List<ScanIssue> {

        loadOpenCv()

        val bitmap = load(original)
        val colour = Mat()
        Utils.bitmapToMat(bitmap, colour)
        bitmap.recycle()

        val gray = Mat()
        Imgproc.cvtColor(colour, gray, Imgproc.COLOR_RGBA2GRAY)
        colour.release()

        val metrics = detector.analyse(gray)
        val issues = QualityRules.pageIssues(metrics, max(gray.cols(), gray.rows()))

        val page = if (crop && metrics.quad != null) straighten(gray, metrics.quad) else gray
        evenOutLight(page)

        val result = Bitmap.createBitmap(page.cols(), page.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(page, result)
        if (page !== gray) page.release()
        gray.release()

        save(result, output)
        result.recycle()

        return issues
    }

    /** High-contrast version, tried only when normal recognition does poorly. */
    fun blackAndWhite(source: Bitmap): Bitmap {

        loadOpenCv()

        val image = Mat()
        Utils.bitmapToMat(source, image)
        Imgproc.cvtColor(image, image, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.adaptiveThreshold(
            image, image, 255.0, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C, Imgproc.THRESH_BINARY, 41, 15.0
        )

        val result = Bitmap.createBitmap(image.cols(), image.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(image, result)
        image.release()

        return result
    }

    fun rotate(source: Bitmap, degrees: Float): Bitmap = Bitmap.createBitmap(
        source, 0, 0, source.width, source.height, Matrix().apply { postRotate(degrees) }, true
    )

    fun rotateFile(file: File, degrees: Float) {
        val source = load(file)
        val rotated = rotate(source, degrees)
        save(rotated, file)
        if (rotated !== source) rotated.recycle()
        source.recycle()
    }

    /** Decodes upright, limited to a size that keeps small print readable without exhausting memory. */
    fun load(file: File, maxSide: Int = MAX_SIDE): Bitmap {

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)

        val longSide = max(bounds.outWidth, bounds.outHeight)
        if (longSide <= 0) throw IOException("Not a readable image")

        var sample = 1
        while (longSide / (sample * 2) >= maxSide) sample *= 2

        val decoded = BitmapFactory.decodeFile(
            file.path, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: throw IOException("Not a readable image")

        val degrees = exifRotation(file)
        val scale = minOf(1f, maxSide / max(decoded.width, decoded.height).toFloat())
        if (degrees == 0f && scale == 1f) return decoded

        val upright = Bitmap.createBitmap(
            decoded, 0, 0, decoded.width, decoded.height,
            Matrix().apply { postScale(scale, scale); postRotate(degrees) }, true
        )
        if (upright !== decoded) decoded.recycle()
        return upright
    }

    fun save(bitmap: Bitmap, file: File) {
        val saved = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (!saved) throw IOException("Could not store the page")
    }

    private fun exifRotation(file: File): Float = try {
        when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: IOException) {
        0f // PNG and others without EXIF
    }

    private fun straighten(image: Mat, quad: Quad): Mat {

        val points = quad.corners.map { Point(it.x.toDouble() * image.cols(), it.y.toDouble() * image.rows()) }
        val (topLeft, topRight, bottomRight, bottomLeft) = points

        fun distance(a: Point, b: Point) = Math.hypot(a.x - b.x, a.y - b.y)
        val width = max(distance(topLeft, topRight), distance(bottomLeft, bottomRight))
        val height = max(distance(topLeft, bottomLeft), distance(topRight, bottomRight))

        val from = MatOfPoint2f(*points.toTypedArray())
        val to = MatOfPoint2f(Point(0.0, 0.0), Point(width, 0.0), Point(width, height), Point(0.0, height))
        val transform = Imgproc.getPerspectiveTransform(from, to)

        val result = Mat()
        Imgproc.warpPerspective(image, result, transform, Size(width, height), Imgproc.INTER_CUBIC)
        listOf(from, to, transform).forEach(Mat::release)

        return result
    }

    /** Divides by the paper's own brightness, which removes shadows while keeping print intact. */
    private fun evenOutLight(page: Mat) {

        val small = Mat()
        Imgproc.resize(page, small, Size(page.cols() / 4.0, page.rows() / 4.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(15.0, 15.0))
        Imgproc.dilate(small, small, kernel)
        Imgproc.medianBlur(small, small, 21)

        val background = Mat()
        Imgproc.resize(small, background, page.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        Core.divide(page, background, page, 255.0)

        // Light noise reduction that respects edges, then a light sharpen.
        val smooth = Mat()
        Imgproc.bilateralFilter(page, smooth, 5, 20.0, 20.0)
        val soft = Mat()
        Imgproc.GaussianBlur(smooth, soft, Size(0.0, 0.0), 1.5)
        Core.addWeighted(smooth, 1.4, soft, -0.4, 0.0, page)

        listOf(small, kernel, background, smooth, soft).forEach(Mat::release)
    }

    companion object {
        private const val MAX_SIDE = 3200

        /** Safe to call repeatedly; the library is only loaded once. */
        fun loadOpenCv() {
            check(OpenCVLoader.initLocal()) { "Image processing is not supported on this device" }
        }
    }
}
