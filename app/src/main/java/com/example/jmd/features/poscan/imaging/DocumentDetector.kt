package com.example.jmd.features.poscan.imaging

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDouble
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max

/**
 * Finds the sheet of paper in a greyscale image and measures image quality.
 * Everything runs on a small copy, so it is cheap enough for live frames.
 */
class DocumentDetector {

    fun analyse(gray: Mat): ImageMetrics {

        val scale = WORK_SIZE / max(gray.cols(), gray.rows()).toDouble()
        val small = Mat()
        Imgproc.resize(gray, small, Size(gray.cols() * scale, gray.rows() * scale), 0.0, 0.0, Imgproc.INTER_AREA)

        val quad = findPaper(small)
        val mask = maskOf(quad, small)

        try {
            return ImageMetrics(
                quad = quad,
                brightness = Core.mean(small, mask).`val`[0],
                sharpness = sharpness(gray, quad),
                overexposedShare = share(small, mask, openingSize = 0.0),
                glareShare = share(small, mask, openingSize = 9.0),
                lightEvenness = lightEvenness(small, mask),
                fillsFrame = quad == null && paperReachesEdges(small)
            )
        } finally {
            small.release()
            mask.release()
        }
    }

    // ── Paper detection ─────────────────────────────────────────

    private fun findPaper(image: Mat): Quad? {

        val blurred = Mat()
        Imgproc.GaussianBlur(image, blurred, Size(5.0, 5.0), 0.0)
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))

        // Edges work on patterned desks; brightness works when the paper edge is soft.
        val edges = Mat()
        Imgproc.Canny(blurred, edges, 40.0, 120.0)
        Imgproc.dilate(edges, edges, kernel)

        val bright = Mat()
        Imgproc.threshold(blurred, bright, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
        Imgproc.morphologyEx(bright, bright, Imgproc.MORPH_CLOSE, kernel)

        val best = (quadsIn(edges, image) + quadsIn(bright, image))
            .sortedByDescending { it.area }
            .firstOrNull { isPaper(it, image) }

        listOf(blurred, kernel, edges, bright).forEach(Mat::release)

        return best
    }

    private fun quadsIn(binary: Mat, image: Mat): List<Quad> {

        val contours = mutableListOf<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(binary, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
        hierarchy.release()

        val minArea = image.total() * MIN_AREA_SHARE

        return contours.mapNotNull { contour ->

            val curve = MatOfPoint2f(*contour.toArray())
            val outline = MatOfPoint2f()

            val quad = if (Imgproc.contourArea(contour) > minArea) {
                Imgproc.approxPolyDP(curve, outline, 0.02 * Imgproc.arcLength(curve, true), true)
                val points = outline.toArray()
                val isConvex = points.size == 4 && MatOfPoint(*points).let { polygon ->
                    Imgproc.isContourConvex(polygon).also { polygon.release() }
                }
                if (isConvex) toQuad(points, image) else null
            } else {
                null
            }

            listOf(contour, curve, outline).forEach(Mat::release)
            quad
        }
    }

    /**
     * A table frame or logo is also a rectangle. Paper is different because it
     * is brighter than whatever lies just outside it.
     */
    private fun isPaper(quad: Quad, image: Mat): Boolean {

        val inside = maskOf(quad, image)
        val expanded = Mat()
        val ring = Mat()
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(21.0, 21.0))

        Imgproc.dilate(inside, expanded, kernel)
        Core.subtract(expanded, inside, ring)

        val hasSurroundings = Core.countNonZero(ring) > image.total() * 0.01
        val paper = Core.mean(image, inside).`val`[0]
        val difference = paper - Core.mean(image, ring).`val`[0]

        // A small bright box may be part of a page; a distant page lies on something darker all round.
        val isDistantPage = quad.area >= SMALL_AREA || run {
            Core.bitwise_not(inside, ring)
            paper - Core.mean(image, ring).`val`[0] > MIN_PAPER_CONTRAST
        }

        listOf(inside, expanded, ring, kernel).forEach(Mat::release)

        return hasSurroundings && difference > MIN_PAPER_CONTRAST && isDistantPage
    }

    /** With the print removed, paper is bright and even along most of the picture's border. */
    private fun paperReachesEdges(image: Mat): Boolean {

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(25.0, 25.0))
        val paper = Mat()
        Imgproc.dilate(image, paper, kernel)

        val border = Mat(image.size(), CvType.CV_8UC1, Scalar(255.0))
        Imgproc.rectangle(border, Point(12.0, 12.0), Point(image.cols() - 13.0, image.rows() - 13.0), Scalar(0.0), -1)

        val brightest = Core.minMaxLoc(paper).maxVal
        val bright = Mat()
        Imgproc.threshold(paper, bright, brightest * 0.65, 255.0, Imgproc.THRESH_BINARY)
        Core.bitwise_and(bright, border, bright)
        val share = Core.countNonZero(bright).toDouble() / Core.countNonZero(border)

        // A bare wall or desk is even too, but has no print on it.
        val limit = Mat()
        val print = Mat()
        paper.convertTo(limit, -1, PRINT_DARKNESS)
        Core.compare(image, limit, print, Core.CMP_LT)
        val hasPrint = Core.countNonZero(print) > image.total() * MIN_PRINT_SHARE

        listOf(kernel, paper, border, bright, limit, print).forEach(Mat::release)

        return brightest > MIN_PAPER_BRIGHTNESS && share > 0.8 && hasPrint
    }

    private fun toQuad(points: Array<Point>, image: Mat): Quad {

        fun corner(point: Point) =
            Corner((point.x / image.cols()).toFloat(), (point.y / image.rows()).toFloat())

        return Quad(
            topLeft = corner(points.minBy { it.x + it.y }),
            topRight = corner(points.maxBy { it.x - it.y }),
            bottomRight = corner(points.maxBy { it.x + it.y }),
            bottomLeft = corner(points.minBy { it.x - it.y })
        )
    }

    private fun maskOf(quad: Quad?, image: Mat): Mat {

        if (quad == null) return Mat(image.size(), CvType.CV_8UC1, Scalar(255.0))

        val mask = Mat.zeros(image.size(), CvType.CV_8UC1)
        val polygon = MatOfPoint(
            *quad.corners.map { Point(it.x.toDouble() * image.cols(), it.y.toDouble() * image.rows()) }.toTypedArray()
        )
        Imgproc.fillConvexPoly(mask, polygon, Scalar(255.0))
        polygon.release()

        return mask
    }

    // ── Measurements ────────────────────────────────────────────

    /**
     * Variance of the second derivative, at one fixed scale so photos and frames
     * are comparable. Movement blurs along one direction only and leaves the
     * other sharp, so the weaker direction decides.
     */
    private fun sharpness(gray: Mat, quad: Quad?): Double {

        val scale = minOf(1.0, SHARPNESS_SIZE / max(gray.cols(), gray.rows()).toDouble())
        val image = Mat()
        Imgproc.resize(gray, image, Size(gray.cols() * scale, gray.rows() * scale), 0.0, 0.0, Imgproc.INTER_AREA)

        val mask = maskOf(quad, image)
        // The paper's own outline is always a strong edge; only its content should count.
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(25.0, 25.0))
        Imgproc.erode(mask, mask, kernel)

        val detail = Mat()
        val mean = MatOfDouble()
        val deviation = MatOfDouble()

        fun detailAlong(x: Int, y: Int): Double {
            Imgproc.Sobel(image, detail, CvType.CV_16S, x, y, 1)
            Core.meanStdDev(detail, mean, deviation, mask)
            return deviation.toArray()[0].let { it * it }
        }
        val value = 2 * minOf(detailAlong(2, 0), detailAlong(0, 2))

        listOf(image, mask, kernel, detail, mean, deviation).forEach(Mat::release)

        return value
    }

    /** Share of the page that is blown out; opening keeps only patches, which is what glare looks like. */
    private fun share(image: Mat, mask: Mat, openingSize: Double): Double {

        val blown = Mat()
        Imgproc.threshold(image, blown, BLOWN_OUT, 255.0, Imgproc.THRESH_BINARY)
        Core.bitwise_and(blown, mask, blown)

        if (openingSize > 0) {
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(openingSize, openingSize))
            Imgproc.morphologyEx(blown, blown, Imgproc.MORPH_OPEN, kernel)
            kernel.release()
        }

        val result = Core.countNonZero(blown).toDouble() / max(1, Core.countNonZero(mask))
        blown.release()
        return result
    }

    private fun lightEvenness(image: Mat, mask: Mat): Double {

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(25.0, 25.0))
        val paper = Mat()
        val inner = Mat()

        // Dilation removes dark text, leaving the brightness of the paper itself.
        Imgproc.dilate(image, paper, kernel)
        Imgproc.erode(mask, inner, kernel)

        val range = Core.minMaxLoc(paper, inner)
        listOf(kernel, paper, inner).forEach(Mat::release)

        return if (range.maxVal <= 0) 1.0 else range.minVal / range.maxVal
    }

    private companion object {
        const val WORK_SIZE = 640.0
        const val SHARPNESS_SIZE = 1280.0
        const val MIN_AREA_SHARE = 0.04
        const val SMALL_AREA = 0.12f
        const val MIN_PAPER_BRIGHTNESS = 90.0
        const val PRINT_DARKNESS = 0.75
        const val MIN_PRINT_SHARE = 0.003
        const val MIN_PAPER_CONTRAST = 18.0
        const val BLOWN_OUT = 251.0
    }
}
