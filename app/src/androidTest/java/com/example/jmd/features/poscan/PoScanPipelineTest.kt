package com.example.jmd.features.poscan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.UiText
import com.example.core.states.StateRepository
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.extraction.PoExtractor
import com.example.jmd.features.poscan.extraction.PoValidator
import com.example.jmd.features.poscan.imaging.DocumentDetector
import com.example.jmd.features.poscan.imaging.ImageMetrics
import com.example.jmd.features.poscan.imaging.ImportException
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.QualityRules
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.imaging.ScanIssue
import com.example.jmd.features.poscan.ocr.MlKitOcrEngine
import com.example.jmd.features.poscan.ocr.PageFiles
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.PoReader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * Runs the real OpenCV and ML Kit code on a drawn purchase order.
 * It uses only temporary files and never opens the invoice database.
 */
@RunWith(AndroidJUnit4::class)
class PoScanPipelineTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = ScanFileStore(context)
    private val images = PageImageProcessor()

    @Before
    fun loadLibrary() = PageImageProcessor.loadOpenCv()

    @After
    fun cleanUp() = files.clear()

    private fun paint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = size
    }

    /** An A4 page with a bordered table, as black text on slightly grey paper. */
    private fun page(): Bitmap {

        val bitmap = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.rgb(225, 225, 222)) }
        val text = paint(26f)

        fun row(y: Float, vararg cells: Pair<Float, String>) =
            cells.forEach { (x, value) -> canvas.drawText(value, x, y, text) }

        row(110f, 90f to "ACME FABRICATORS PVT LTD")
        row(190f, 90f to "Purchase Order No: 0025000118", 760f to "PO Date: 05/11/2025")
        row(270f, 90f to "Vendor:", 760f to "Ship To:")
        row(310f, 90f to "JMD Enterprises", 760f to "Acme Plant 2")
        row(350f, 90f to "Dhankutti, Kanpur", 760f to "Pune, Maharashtra - 411001")

        val columns = floatArrayOf(90f, 180f, 560f, 690f, 820f, 930f, 1130f)
        row(520f, 100f to "Sr", 190f to "Description", 570f to "HSN", 700f to "Qty", 830f to "UOM", 940f to "Rate")
        row(580f, 100f to "1", 190f to "MS Angle 50x50", 570f to "7216", 700f to "100", 830f to "KG", 940f to "50.00")
        row(640f, 100f to "2", 190f to "Flat bar", 570f to "7215", 700f to "20", 830f to "NOS", 940f to "1,250.50")

        val line = paint(1f).apply { strokeWidth = 3f }
        listOf(480f, 540f, 600f, 660f).forEach { canvas.drawLine(90f, it, 1130f, it, line) }
        columns.forEach { canvas.drawLine(it, 480f, it, 660f, line) }

        row(740f, 90f to "GST @ 18 %")
        row(790f, 90f to "Grand Total: Rs. 35,411.80")

        return bitmap
    }

    /** The page lying on a dark desk, seen slightly from the side. */
    private fun photo(corners: FloatArray = floatArrayOf(260f, 220f, 1530f, 260f, 1600f, 2130f, 190f, 2090f)): Bitmap {

        val page = page()
        val photo = Bitmap.createBitmap(1800, 2400, Bitmap.Config.ARGB_8888)
        val w = page.width.toFloat()
        val h = page.height.toFloat()

        Canvas(photo).apply {
            drawColor(Color.rgb(70, 60, 50))
            drawBitmap(
                page,
                Matrix().apply { setPolyToPoly(floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h), 0, corners, 0, 4) },
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
        }
        return photo
    }

    private fun measure(bitmap: Bitmap): ImageMetrics {
        val mat = Mat()
        Utils.bitmapToMat(bitmap, mat)
        Imgproc.cvtColor(mat, mat, Imgproc.COLOR_RGBA2GRAY)
        return DocumentDetector().analyse(mat).also { mat.release() }
    }

    private fun Bitmap.withColour(scale: Float, shift: Float): Bitmap {
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val matrix = android.graphics.ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, shift, 0f, scale, 0f, 0f, shift, 0f, 0f, scale, 0f, shift, 0f, 0f, 0f, 1f, 0f
            )
        )
        Canvas(result).drawBitmap(
            this, 0f, 0f, Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(matrix) }
        )
        return result
    }

    private fun Bitmap.blurred(): Bitmap {
        val small = Bitmap.createScaledBitmap(this, width / 14, height / 14, true)
        return Bitmap.createScaledBitmap(small, width, height, true)
    }

    /** Movement along one direction, which leaves the other direction sharp. */
    private fun Bitmap.shaken(): Bitmap {
        val narrow = Bitmap.createScaledBitmap(this, width / 14, height, true)
        return Bitmap.createScaledBitmap(narrow, width, height, true)
    }

    private fun issues(bitmap: Bitmap) =
        QualityRules.liveIssues(measure(bitmap), isSteady = true, canUseTorch = true)

    @Test
    fun findsAllFourCorners() {
        val quad = measure(photo()).quad

        assertNotNull(quad)
        assertEquals(260f / 1800, quad!!.topLeft.x, 0.02f)
        assertEquals(220f / 2400, quad.topLeft.y, 0.02f)
        assertEquals(1600f / 1800, quad.bottomRight.x, 0.02f)
        assertEquals(2130f / 2400, quad.bottomRight.y, 0.02f)
        assertTrue(issues(photo()).toString(), issues(photo()).none(ScanIssue::blocksCapture))
    }

    @Test
    fun aDistantPageIsFoundAndCroppedAtFullDetail() {

        // Twice the size that is normally loaded, with the page in one corner.
        val far = Bitmap.createBitmap(4800, 6400, Bitmap.Config.RGB_565)
        Canvas(far).apply {
            drawColor(Color.rgb(70, 60, 50))
            drawBitmap(page(), null, android.graphics.Rect(600, 700, 2200, 2963), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val original = files.newFile(".jpg").also { images.save(far, it) }
        far.recycle()
        val processed = files.newFile("_clean.jpg")

        images.process(original, processed, crop = true)

        val cropped = images.load(processed)
        assertEquals(1600f, cropped.width.toFloat(), 40f)
        assertEquals(2263f, cropped.height.toFloat(), 40f)
    }

    @Test
    fun aSidewaysPhotoIsCroppedToTheSamePage() {

        val far = Bitmap.createBitmap(6000, 4000, Bitmap.Config.RGB_565)
        // Stored sideways: the upright page is turned a quarter to the left.
        val left = Bitmap.createBitmap(page(), 0, 0, 1240, 1754, Matrix().apply { postRotate(-90f) }, true)
        Canvas(far).apply {
            drawColor(Color.rgb(70, 60, 50))
            drawBitmap(left, 900f, 500f, null)
        }
        val original = files.newFile(".jpg").also { images.save(far, it) }
        far.recycle()
        android.media.ExifInterface(original.path).apply {
            setAttribute(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_ROTATE_90.toString()
            )
            saveAttributes()
        }
        val processed = files.newFile("_clean.jpg")

        images.process(original, processed, crop = true)

        val cropped = images.load(processed)
        assertEquals(1240f, cropped.width.toFloat(), 40f)
        assertEquals(1754f, cropped.height.toFloat(), 40f)
    }

    @Test
    fun aTableFrameIsNotMistakenForThePage() {
        assertNull(measure(page()).quad)
    }

    @Test
    fun badPhotosGetSpecificMessages() {
        assertTrue(ScanIssue.BLURRY in issues(photo().blurred()))
        assertTrue(ScanIssue.LOW_LIGHT in issues(photo().withColour(0.2f, 0f)))
        assertTrue(ScanIssue.OVEREXPOSED in issues(photo().withColour(1f, 60f)))

        assertTrue(ScanIssue.BLURRY in issues(photo().shaken()))
        assertTrue(ScanIssue.TOO_FAR in issues(photo(floatArrayOf(700f, 900f, 1200f, 900f, 1200f, 1607f, 700f, 1607f))))
        assertTrue(ScanIssue.TOO_CLOSE in issues(photo(floatArrayOf(-200f, -200f, 2000f, -200f, 2000f, 2900f, -200f, 2900f))))

        val cutOff = floatArrayOf(-200f, 220f, 1530f, 260f, 1600f, 2130f, -220f, 2090f)
        assertFalse(issues(photo(cutOff)).none(ScanIssue::blocksCapture))
    }

    @Test
    fun aPhotographedOrderIsReadCorrectly() = runBlocking {

        val original = files.newFile(".jpg").also { images.save(photo(), it) }
        val size = original.length()
        val processed = files.newFile("_clean.jpg")

        assertEquals(emptyList<ScanIssue>(), images.process(original, processed, crop = true))

        val reader = PoReader(PageReader(MlKitOcrEngine(), images), PoExtractor(StateRepository(), PoValidator()))
        val po = reader.read(listOf(PageFiles(original, processed))) { _, _ -> }.document

        assertEquals("0025000118", po.fields[PoField.PO_NUMBER]?.value)
        assertEquals("5/11/2025", po.fields[PoField.PO_DATE]?.value)
        assertEquals("35411.8", po.fields[PoField.TOTAL_VALUE]?.value)
        assertEquals(listOf("100", "20"), po.items.map { it.quantity?.value })
        assertEquals(listOf("50", "1250.5"), po.items.map { it.rate?.value })
        assertEquals("The original must never be changed", size, original.length())
    }

    @Test
    fun damagedAndUnsupportedFilesAreRejected() {

        fun importing(content: String): UiText {
            val file = File(context.cacheDir, "bad_upload").apply { writeText(content) }
            try {
                return assertThrows(ImportException::class.java) { files.import(Uri.fromFile(file), 5) }.text
            } finally {
                file.delete()
            }
        }

        assertEquals(UiText(R.string.scan_error_pdf_damaged), importing("%PDF-1.4 broken content"))
        assertEquals(UiText(R.string.scan_error_file_type), importing("just some plain text"))
    }
}
