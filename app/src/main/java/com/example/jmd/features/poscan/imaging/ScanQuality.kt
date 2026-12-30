package com.example.jmd.features.poscan.imaging

import kotlin.math.abs
import kotlin.math.hypot

/** Position as a fraction of the frame, so it fits the preview, analysis and photo alike. */
data class Corner(val x: Float, val y: Float) {
    fun distanceTo(other: Corner) = hypot(x - other.x, y - other.y)
}

data class Quad(
    val topLeft: Corner,
    val topRight: Corner,
    val bottomRight: Corner,
    val bottomLeft: Corner
) {
    val corners get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    val area: Float
        get() = abs(corners.indices.sumOf { i ->
            val a = corners[i]
            val b = corners[(i + 1) % 4]
            (a.x * b.y - b.x * a.y).toDouble()
        }).toFloat() / 2

    /** 1 when opposite sides are equal; falls as the page is viewed at an angle. */
    val straightness: Float
        get() {
            fun ratio(a: Float, b: Float) = minOf(a, b) / maxOf(a, b, 0.0001f)
            return minOf(
                ratio(topLeft.distanceTo(topRight), bottomLeft.distanceTo(bottomRight)),
                ratio(topLeft.distanceTo(bottomLeft), topRight.distanceTo(bottomRight))
            )
        }

    fun touchesEdge(margin: Float = 0.008f) = corners.any {
        it.x < margin || it.y < margin || it.x > 1 - margin || it.y > 1 - margin
    }

    fun movementTo(other: Quad) =
        corners.zip(other.corners).maxOf { (a, b) -> a.distanceTo(b) }
}

/** Raw measurements of one frame or photo. Brightness is 0..255; shares are 0..1. */
data class ImageMetrics(
    val quad: Quad?,
    val brightness: Double,
    val sharpness: Double,
    val overexposedShare: Double,
    val glareShare: Double,
    /** Darkest divided by brightest paper area; low when a shadow falls on the page. */
    val lightEvenness: Double,
    /** The paper runs past the edges of the picture, so its corners cannot be seen. */
    val fillsFrame: Boolean = false
)

/** Declared in priority order: the first problem found is the one shown. */
enum class ScanIssue(val message: String, val blocksCapture: Boolean = true) {
    LOW_LIGHT("Lighting is insufficient. Please enable torch or move to a brighter location."),
    TOO_DARK("Document is too dark. Move to a brighter location."),
    OVEREXPOSED("Excessive brightness detected. Reduce exposure."),
    TOO_CLOSE("Please move your camera slightly farther away to capture all four corners."),
    NO_CORNERS("Document corners are not fully visible."),
    OUTSIDE_FRAME("Document is partially outside the frame."),
    TOO_FAR("Document is too far away. Please move your camera closer."),
    TILTED("Document is tilted. Align all four corners."),
    MOVING("Hold the camera still."),
    NOT_FOCUSED("Camera is not focused. Hold your device steady and wait for autofocus."),
    BLURRY("Image is blurry. Please hold your camera steady and capture again."),
    GLARE("Glare detected. Please change the camera angle."),
    LOW_RESOLUTION("Image resolution is too low."),
    SHADOW("Shadow on the document. Move it into even light.", blocksCapture = false),
    UNREADABLE("Text is hard to read. Please retake this page.", blocksCapture = false)
}

object QualityRules {

    private const val DARK = 70.0
    private const val OVEREXPOSED_SHARE = 0.55
    private const val GLARE_SHARE = 0.02

    /** Measured on sample photos: print is unreadable below about 55 and readable from about 100. */
    private const val MIN_SHARPNESS = 75.0
    private const val MIN_AREA = 0.30f
    private const val LARGE_AREA = 0.60f
    private const val MIN_STRAIGHTNESS = 0.72f
    private const val MIN_EVENNESS = 0.45
    private const val MIN_LONG_SIDE_PX = 1000

    /** Issues in a live camera frame, most important first. */
    fun liveIssues(
        metrics: ImageMetrics,
        isSteady: Boolean,
        canUseTorch: Boolean,
        isFocusing: Boolean = false
    ): List<ScanIssue> =
        buildList {
            addAll(lightIssues(metrics, canUseTorch))

            val quad = metrics.quad
            when {
                quad == null -> add(if (metrics.fillsFrame) ScanIssue.TOO_CLOSE else ScanIssue.NO_CORNERS)
                quad.touchesEdge() ->
                    add(if (quad.area > LARGE_AREA) ScanIssue.TOO_CLOSE else ScanIssue.OUTSIDE_FRAME)
                quad.area < MIN_AREA -> add(ScanIssue.TOO_FAR)
                quad.straightness < MIN_STRAIGHTNESS -> add(ScanIssue.TILTED)
            }

            if (metrics.sharpness < MIN_SHARPNESS) {
                // The cause decides the advice: focusing takes a moment, movement needs a steady hand.
                add(
                    when {
                        isFocusing -> ScanIssue.NOT_FOCUSED
                        isSteady || metrics.quad == null -> ScanIssue.BLURRY
                        else -> ScanIssue.MOVING
                    }
                )
            }
        }.sorted()

    /** Issues in a captured or imported page. Missing corners are fine: the page may fill the image. */
    fun pageIssues(metrics: ImageMetrics, longSidePx: Int): List<ScanIssue> =
        buildList {
            // Without paper edges this is usually a PDF or flat scan, where pure white is normal.
            addAll(
                lightIssues(metrics, canUseTorch = false)
                    .filter { metrics.quad != null || it == ScanIssue.TOO_DARK }
            )
            if (metrics.sharpness < MIN_SHARPNESS) add(ScanIssue.BLURRY)
            if (longSidePx < MIN_LONG_SIDE_PX) add(ScanIssue.LOW_RESOLUTION)
        }.sorted()

    private fun lightIssues(metrics: ImageMetrics, canUseTorch: Boolean) = buildList {
        when {
            metrics.brightness < DARK ->
                add(if (canUseTorch) ScanIssue.LOW_LIGHT else ScanIssue.TOO_DARK)

            metrics.overexposedShare > OVEREXPOSED_SHARE -> add(ScanIssue.OVEREXPOSED)
            metrics.glareShare > GLARE_SHARE -> add(ScanIssue.GLARE)
        }
        if (metrics.lightEvenness < MIN_EVENNESS) add(ScanIssue.SHADOW)
    }
}

/** Decides when the page has been held still for long enough to capture automatically. */
class StabilityTracker(
    private val requiredFrames: Int = 6,
    private val maxMovement: Float = 0.012f
) {
    private var previous: Quad? = null
    private var steadyFrames = 0

    /** True when the page barely moved since the last frame. */
    val isSteady get() = steadyFrames >= 1

    val isReady get() = steadyFrames >= requiredFrames

    fun add(quad: Quad?) {
        val last = previous
        steadyFrames = if (quad != null && last != null && quad.movementTo(last) < maxMovement) {
            steadyFrames + 1
        } else {
            0
        }
        previous = quad
    }

    fun reset() {
        previous = null
        steadyFrames = 0
    }
}

/**
 * Keeps guidance readable: a new message must persist for a moment before it
 * replaces the current one, so text does not flicker while the user adjusts.
 */
class GuidanceThrottle(private val settleMs: Long = 500, private val minVisibleMs: Long = 1200) {

    private var shown: ScanIssue? = null
    private var shownAt = Long.MIN_VALUE / 2
    private var candidate: ScanIssue? = null
    private var candidateSince = 0L

    fun update(issue: ScanIssue?, now: Long): ScanIssue? {

        if (issue != candidate) {
            candidate = issue
            candidateSince = now
        }

        val settled = now - candidateSince >= settleMs
        val seenLongEnough = now - shownAt >= minVisibleMs

        if (candidate != shown && settled && seenLongEnough) {
            shown = candidate
            shownAt = now
        }

        return shown
    }
}
