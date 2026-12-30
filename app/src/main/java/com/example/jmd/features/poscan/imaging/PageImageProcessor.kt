package com.example.jmd.features.poscan.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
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

        val page = if (crop && metrics.quad != null) {
            closeUp(original, metrics.quad, gray) ?: straighten(gray, metrics.quad)
        } else {
            gray
        }
        // Judged after cropping: a distant page has few pixels however large the photo is.
        val issues = QualityRules.pageIssues(metrics, max(page.cols(), page.rows()))
        evenOutLight(page)

        val result = Bitmap.createBitmap(page.cols(), page.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(page, result)
        if (page !== gray) page.release()
        gray.release()

        save(result, output)
        result.recycle()

        return issues
    }

    /** Enlarged where the print is small, then sharpened. Only a second opinion; never shown or stored. */
    fun sharpened(file: File): Bitmap = treated(file) { image ->

        val scale = ENLARGED_SIDE / max(image.cols(), image.rows())
        if (scale > 1) Imgproc.resize(image, image, Size(), scale, scale, Imgproc.INTER_CUBIC)

        val soft = Mat()
        Imgproc.GaussianBlur(image, soft, Size(0.0, 0.0), 3.0)
        Core.addWeighted(image, 2.0, soft, -1.0, 0.0, image)
        soft.release()
    }

    /** Averaging neighbouring pixels cancels the grain of low-light photos. */
    fun smoothed(file: File): Bitmap = treated(file) { image ->
        val scale = SMOOTHED_SIDE / max(image.cols(), image.rows())
        if (scale < 1) Imgproc.resize(image, image, Size(), scale, scale, Imgproc.INTER_AREA)
    }

    private fun treated(file: File, treat: (Mat) -> Unit): Bitmap {

        loadOpenCv()

        val source = load(file)
        val image = Mat()
        Utils.bitmapToMat(source, image)
        source.recycle()
        Imgproc.cvtColor(image, image, Imgproc.COLOR_RGBA2GRAY)
        treat(image)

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

    /**
     * The page cut from the full-resolution photo. [loaded] was scaled down to
     * save memory, which costs a distant page the detail it needs. Null when
     * the photo has nothing more to give.
     */
    private fun closeUp(original: File, quad: Quad, loaded: Mat): Mat? {

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        val fullSide = max(width, height)
        val loadedSide = max(loaded.cols(), loaded.rows())
        val loadedPageSide = max(
            (quad.corners.maxOf { it.x } - quad.corners.minOf { it.x }) * loaded.cols(),
            (quad.corners.maxOf { it.y } - quad.corners.minOf { it.y }) * loaded.rows()
        )
        // A near page already has all the detail it needs, and scaling has averaged out its grain.
        if (loadedPageSide >= ENOUGH_DETAIL_SIDE) return null

        // The page with a small margin, as fractions of the upright photo
        val left = (quad.corners.minOf { it.x } - CLOSE_UP_MARGIN).coerceAtLeast(0f)
        val top = (quad.corners.minOf { it.y } - CLOSE_UP_MARGIN).coerceAtLeast(0f)
        val right = (quad.corners.maxOf { it.x } + CLOSE_UP_MARGIN).coerceAtMost(1f)
        val bottom = (quad.corners.maxOf { it.y } + CLOSE_UP_MARGIN).coerceAtMost(1f)

        var sample = 1
        while (fullSide * max(right - left, bottom - top) / sample > MAX_CLOSE_UP_SIDE) sample *= 2
        if (fullSide / sample < loadedSide * 1.1) return null

        // The file may be stored sideways, so the area is turned back to match it.
        val degrees = exifRotation(original)
        val area = when (degrees) {
            90f -> RectF(top, 1 - right, bottom, 1 - left)
            180f -> RectF(1 - right, 1 - bottom, 1 - left, 1 - top)
            270f -> RectF(1 - bottom, left, 1 - top, right)
            else -> RectF(left, top, right, bottom)
        }
        val pixels = Rect(
            (area.left * width).toInt(), (area.top * height).toInt(),
            (area.right * width).toInt(), (area.bottom * height).toInt()
        )

        val part = try {
            @Suppress("DEPRECATION") // The replacement needs Android 12.
            val decoder = BitmapRegionDecoder.newInstance(original.path, false)
            try {
                decoder?.decodeRegion(pixels, BitmapFactory.Options().apply { inSampleSize = sample })
            } finally {
                decoder?.recycle()
            }
        } catch (_: IOException) {
            null // Not a format that can be read in parts
        } ?: return null

        val upright = if (degrees == 0f) part else rotate(part, degrees)
        if (upright !== part) part.recycle()

        val gray = Mat()
        Utils.bitmapToMat(upright, gray)
        upright.recycle()
        Imgproc.cvtColor(gray, gray, Imgproc.COLOR_RGBA2GRAY)

        fun Corner.inPart() = Corner((x - left) / (right - left), (y - top) / (bottom - top))
        val page = straighten(
            gray,
            Quad(quad.topLeft.inPart(), quad.topRight.inPart(), quad.bottomRight.inPart(), quad.bottomLeft.inPart())
        )
        gray.release()

        return page
    }

    private fun straighten(image: Mat, quad: Quad): Mat {

        val points = quad.corners.map { Point(it.x.toDouble() * image.cols(), it.y.toDouble() * image.rows()) }
        val (topLeft, topRight, bottomRight, bottomLeft) = points

        fun distance(a: Point, b: Point) = Math.hypot(a.x - b.x, a.y - b.y)
        val fullWidth = max(distance(topLeft, topRight), distance(bottomLeft, bottomRight))
        val fullHeight = max(distance(topLeft, bottomLeft), distance(topRight, bottomRight))
        val scale = minOf(1.0, MAX_SIDE / max(fullWidth, fullHeight))
        val width = fullWidth * scale
        val height = fullHeight * scale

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
        private const val MAX_CLOSE_UP_SIDE = 4200
        private const val ENOUGH_DETAIL_SIDE = 2200
        private const val CLOSE_UP_MARGIN = 0.01f
        private const val ENLARGED_SIDE = 3000.0
        private const val SMOOTHED_SIDE = 1600.0

        /** Safe to call repeatedly; the library is only loaded once. */
        fun loadOpenCv() {
            check(OpenCVLoader.initLocal()) { "Image processing is not supported on this device" }
        }
    }
}
