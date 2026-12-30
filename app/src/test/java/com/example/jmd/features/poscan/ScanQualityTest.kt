package com.example.jmd.features.poscan

import com.example.jmd.features.poscan.imaging.Corner
import com.example.jmd.features.poscan.imaging.GuidanceThrottle
import com.example.jmd.features.poscan.imaging.ImageMetrics
import com.example.jmd.features.poscan.imaging.Quad
import com.example.jmd.features.poscan.imaging.QualityRules
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.imaging.StabilityTracker
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ScanQualityTest {

    private fun rectangle(left: Float, top: Float, right: Float, bottom: Float) =
        Quad(Corner(left, top), Corner(right, top), Corner(right, bottom), Corner(left, bottom))

    private val good = ImageMetrics(
        quad = rectangle(0.1f, 0.1f, 0.9f, 0.9f),
        brightness = 180.0, sharpness = 400.0,
        overexposedShare = 0.0, glareShare = 0.0, lightEvenness = 0.8
    )

    private fun firstIssue(metrics: ImageMetrics, steady: Boolean = true, torch: Boolean = true) =
        QualityRules.liveIssues(metrics, steady, torch).firstOrNull()

    @Test
    fun `a clear page has no issues`() {
        assertThat(firstIssue(good)).isNull()
    }

    @Test
    fun `each problem has its own message`() {
        assertThat(firstIssue(good.copy(quad = null))).isEqualTo(ScanIssue.NO_CORNERS)
        assertThat(firstIssue(good.copy(quad = rectangle(0f, 0.1f, 0.5f, 0.9f)))).isEqualTo(ScanIssue.OUTSIDE_FRAME)
        assertThat(firstIssue(good.copy(quad = rectangle(0.3f, 0.3f, 0.7f, 0.7f)))).isEqualTo(ScanIssue.TOO_FAR)
        assertThat(firstIssue(good.copy(sharpness = 10.0))).isEqualTo(ScanIssue.BLURRY)
        assertThat(firstIssue(good.copy(sharpness = 10.0), steady = false)).isEqualTo(ScanIssue.MOVING)
        assertThat(firstIssue(good.copy(quad = null, fillsFrame = true))).isEqualTo(ScanIssue.TOO_CLOSE)
        assertThat(firstIssue(good.copy(quad = rectangle(0f, 0f, 0.95f, 0.95f)))).isEqualTo(ScanIssue.TOO_CLOSE)
        assertThat(firstIssue(good.copy(overexposedShare = 0.8, glareShare = 0.8))).isEqualTo(ScanIssue.OVEREXPOSED)
        assertThat(firstIssue(good.copy(glareShare = 0.05))).isEqualTo(ScanIssue.GLARE)
        assertThat(firstIssue(good.copy(lightEvenness = 0.3))).isEqualTo(ScanIssue.SHADOW)
    }

    @Test
    fun `a page seen at a steep angle is tilted`() {
        val slanted = Quad(Corner(0.3f, 0.1f), Corner(0.7f, 0.1f), Corner(0.95f, 0.9f), Corner(0.05f, 0.9f))

        assertThat(firstIssue(good.copy(quad = slanted))).isEqualTo(ScanIssue.TILTED)
    }

    @Test
    fun `a soft image while the camera is focusing asks the user to wait`() {
        fun issue(sharpness: Double) = QualityRules
            .liveIssues(good.copy(sharpness = sharpness), isSteady = true, canUseTorch = false, isFocusing = true)
            .firstOrNull()

        assertThat(issue(10.0)).isEqualTo(ScanIssue.NOT_FOCUSED)
        assertThat(issue(400.0)).isNull()
    }

    @Test
    fun `torch is only suggested when it can help`() {
        val dark = good.copy(brightness = 30.0)

        assertThat(firstIssue(dark, torch = true)).isEqualTo(ScanIssue.LOW_LIGHT)
        assertThat(firstIssue(dark, torch = false)).isEqualTo(ScanIssue.TOO_DARK)
    }

    @Test
    fun `a shadow warns but does not block capture`() {
        assertThat(ScanIssue.SHADOW.blocksCapture).isFalse()
        assertThat(ScanIssue.BLURRY.blocksCapture).isTrue()
    }

    @Test
    fun `small images are reported after capture`() {
        assertThat(QualityRules.pageIssues(good, longSidePx = 640)).containsExactly(ScanIssue.LOW_RESOLUTION)
        assertThat(QualityRules.pageIssues(good.copy(quad = null), longSidePx = 3000)).isEmpty()
    }

    @Test
    fun `white PDF margins are not reported as glare`() {
        val pdf = good.copy(quad = null, glareShare = 0.3, overexposedShare = 0.7)

        assertThat(QualityRules.pageIssues(pdf, longSidePx = 2800)).isEmpty()
        assertThat(QualityRules.pageIssues(good.copy(glareShare = 0.3), 2800)).containsExactly(ScanIssue.GLARE)
    }

    @Test
    fun `auto capture waits for a steady page and restarts after movement`() {
        val tracker = StabilityTracker(requiredFrames = 3)
        val page = rectangle(0.1f, 0.1f, 0.9f, 0.9f)

        repeat(3) { tracker.add(page) }
        assertThat(tracker.isReady).isFalse()
        tracker.add(page)
        assertThat(tracker.isReady).isTrue()

        tracker.add(rectangle(0.2f, 0.1f, 0.9f, 0.9f))
        assertThat(tracker.isReady).isFalse()
        tracker.add(null)
        assertThat(tracker.isSteady).isFalse()
    }

    @Test
    fun `guidance ignores a problem that lasts only a moment`() {
        val throttle = GuidanceThrottle(settleMs = 500, minVisibleMs = 1200)

        assertThat(throttle.update(ScanIssue.GLARE, 0)).isNull()
        assertThat(throttle.update(ScanIssue.GLARE, 600)).isEqualTo(ScanIssue.GLARE)
        assertThat(throttle.update(ScanIssue.BLURRY, 700)).isEqualTo(ScanIssue.GLARE)
        assertThat(throttle.update(ScanIssue.BLURRY, 1300)).isEqualTo(ScanIssue.GLARE)
        assertThat(throttle.update(ScanIssue.BLURRY, 1900)).isEqualTo(ScanIssue.BLURRY)
    }
}
