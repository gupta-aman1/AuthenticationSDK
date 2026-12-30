package com.example.jmd.features.poscan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.jmd.features.poscan.imaging.PageImageProcessor
import com.example.jmd.features.poscan.imaging.ScanFileStore
import com.example.jmd.features.poscan.ocr.MlKitOcrEngine
import com.example.jmd.features.poscan.ocr.PageReader
import com.example.jmd.features.poscan.ocr.Reading
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import kotlin.math.max
import kotlin.math.sin

/** TEMPORARY: records what OCR really returns for realistic photos. Never opens the invoice database. */
@RunWith(AndroidJUnit4::class)
class TempCorpusTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = ScanFileStore(context)
    private val images = PageImageProcessor()
    private val reader = PageReader(MlKitOcrEngine(), images)

    @Before fun load() = PageImageProcessor.loadOpenCv()
    @After fun clean() = files.clear()

    // ── Documents ───────────────────────────────────────────────

    private fun gray(bitmap: Bitmap): Mat = Mat().also {
        Utils.bitmapToMat(bitmap, it); bitmap.recycle()
        Imgproc.cvtColor(it, it, Imgproc.COLOR_RGBA2GRAY)
        Core.multiply(it, Scalar(0.88), it)
    }

    private fun sample(): Mat {
        val bitmap = Bitmap.createBitmap(2100, 2970, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        PdfRenderer(ParcelFileDescriptor.open(File(context.cacheDir, "po_sample.pdf"), ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            pdf.openPage(0).use { it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT) }
        }
        return gray(bitmap)
    }

    private class Sheet {
        val bitmap: Bitmap = Bitmap.createBitmap(2100, 2970, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        private val canvas = Canvas(bitmap)
        val plain = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 34f; typeface = Typeface.SANS_SERIF }
        val bold = Paint(plain).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        private val pen = Paint().apply { strokeWidth = 3f }
        fun text(x: Float, y: Float, s: String, p: Paint = plain) = canvas.drawText(s, x, y, p)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(x1, y1, x2, y2, pen)
        fun box(l: Float, t: Float, r: Float, b: Float) { line(l, t, r, t); line(l, b, r, b); line(l, t, l, b); line(r, t, r, b) }
    }

    private fun Sheet.head(po: String, date: String) {
        text(1050f, 130f, "WESTERN RAILWAY", bold)
        text(120f, 185f, "P.O.No.: $po dated $date", bold)
        text(1000f, 185f, "PURCHASE ORDER (STOCK)", bold)
        box(100f, 200f, 2000f, 520f)
        listOf("To,", "J.M.D. ENTERPRISES", "118/2 DHANKUTTI, KANPUR", "Uttar Pradesh, India, 208001").forEachIndexed { i, s -> text(120f, 245f + i * 48, s) }
        listOf("From,", "Office of Dy. CMM, General Stores Depot,", "Western Railway", "Station Road", "Jaipur", "302006").forEachIndexed { i, s -> text(1000f, 245f + i * 48, s) }
        text(120f, 570f, "With reference to your Bid Id No.28514771 dated 02/08/25 against this office Tender No.61250417")
    }

    private fun Sheet.sign(y: Float) {
        text(1150f, y, "Digitally Signed by MOHAN LAL"); text(1500f, y + 48, "VERMA, SSE"); text(1300f, y + 140, "for Dy.CMM/GSD/JP/WR")
    }

    /** Railway layout with one labelled block per item. */
    private fun blocks(): Mat = Sheet().apply {
        head("61250417200159", "12-AUG-25")
        text(120f, 640f, "Total Order Value: Rs.86,317.00 (Rupees Eighty-Six Thousand Three Hundred Seventeen only)", plain)
        val items = listOf(
            arrayOf("302550110023", "25", "Hexagonal head bolt M16 x 60 mm, high tensile, property class", "8.8 with nut and spring washer, zinc plated as per IS 1364.", "240.00", "Two Hundred Forty"),
            arrayOf("302550110187", "12", "Rubber moulded hose pipe 25 mm bore x 610 mm long for air", "brake system of BG coaches to RDSO specification.", "1,850.00", "One Thousand Eight Hundred Fifty"),
            arrayOf("302550114409", "60", "Mild steel flat 50 x 6 mm in random length.", "", "750.00", "Seven Hundred Fifty")
        )
        var y = 700f
        items.forEach { (pl, qty, d1, d2, rate, words) ->
            box(100f, y, 2000f, y + 330)
            text(120f, y + 45, "PL No :"); text(120f, y + 93, pl)
            text(560f, y + 45, "Item Qty : $qty Nos."); text(1250f, y + 45, "Inspection agency : Consignee")
            line(100f, y + 110, 2000f, y + 110)
            text(120f, y + 155, "Description : $d1"); text(120f, y + 203, d2)
            text(120f, y + 251, "(Warranty Period : Upto 12 months from the date of delivery.)")
            line(100f, y + 268, 2000f, y + 268)
            text(120f, y + 312, "Basic Rate: Rs. $rate (Rupees $words only)", bold)
            y += 350
        }
        text(120f, y + 50, "GST @ 18 %"); text(120f, y + 110, "Other Terms and Conditions", bold)
        sign(2300f)
    }.let { gray(it.bitmap) }

    private operator fun <T> Array<T>.component6() = this[5]

    /** Ruled table with separate base, tax and total columns, and wrapped descriptions. */
    private fun ruled(): Mat = Sheet().apply {
        head("0061250900337", "05-SEP-25")
        val x = floatArrayOf(100f, 190f, 480f, 1000f, 1130f, 1250f, 1430f, 1640f, 1740f, 2000f)
        val rows = listOf(
            listOf(listOf("Sr.", "No."), listOf("PL No."), listOf("Item Description"), listOf("Qty"), listOf("Unit"), listOf("Basic", "Rate"), listOf("Basic", "Amount"), listOf("GST", "%"), listOf("Total", "Amount")),
            listOf(listOf("1"), listOf("701240550012"), listOf("Gasket sheet compressed", "asbestos free 3 mm thick", "size 1500 x 1000 mm"), listOf("8"), listOf("Nos"), listOf("1,250.00"), listOf("10,000.00"), listOf("18"), listOf("11,800.00")),
            listOf(listOf("2"), listOf("701240550048"), listOf("Copper tube 12 mm OD"), listOf("45.5"), listOf("Mtr"), listOf("310.00"), listOf("14,105.00"), listOf("18"), listOf("16,643.90")),
            listOf(listOf("3"), listOf("701240550117"), listOf("Pressure gauge 0-10 kg/cm2", "dial 100 mm, bottom entry"), listOf("6"), listOf("Nos"), listOf("875.50"), listOf("5,253.00"), listOf("18"), listOf("6,198.54")),
            listOf(listOf("4"), listOf("701240550223"), listOf("Teflon tape 12 mm x 10 m"), listOf("100"), listOf("Roll"), listOf("18.00"), listOf("1,800.00"), listOf("18"), listOf("2,124.00"))
        )
        var y = 640f
        line(100f, y, 2000f, y)
        val small = Paint(plain).apply { textSize = 31f }
        rows.forEachIndexed { r, cells ->
            val h = cells.maxOf { it.size } * 44f + 26f
            cells.forEachIndexed { c, lines -> lines.forEachIndexed { i, s -> text(x[c] + 12, y + 44 + i * 44, s, if (r == 0) bold.also { it.textSize = 31f } else small) } }
            y += h
            line(100f, y, 2000f, y)
        }
        x.forEach { line(it, 640f, it, y) }
        text(1250f, y + 60, "Total Order Value: Rs. 36,766.44", plain)
        sign(2000f)
    }.let { gray(it.bitmap) }

    /** Private-company layout without ruled lines and with other headings. */
    private fun plainTable(): Mat = Sheet().apply {
        text(120f, 140f, "SHARDA ENGINEERING WORKS PVT LTD", bold)
        text(120f, 190f, "Plot 14, Industrial Area, Lucknow - 226008")
        text(800f, 280f, "PURCHASE ORDER", bold)
        text(120f, 350f, "PO No."); text(420f, 350f, "4500019832"); text(1250f, 350f, "PO Date"); text(1550f, 350f, "14/10/2025")
        text(120f, 400f, "Quotation No."); text(420f, 400f, "77120"); text(1250f, 400f, "Vendor Code"); text(1550f, 400f, "100482")
        text(120f, 490f, "Vendor:", bold); text(120f, 540f, "J.M.D. ENTERPRISES"); text(120f, 588f, "Dhankutti, Kanpur, Uttar Pradesh - 208001")
        val x = floatArrayOf(120f, 220f, 1000f, 1180f, 1330f, 1530f, 1760f)
        listOf("S.N.", "Particulars", "HSN", "Quantity", "UOM", "Unit Price", "Amount (Rs.)").forEachIndexed { i, s -> text(x[i], 720f, s, bold) }
        val rows = listOf(
            listOf("1", "Fabricated bracket for cable tray", "7308", "150", "Nos", "86.50", "12,975.00"),
            listOf("", "with 2 holes, powder coated grey"),
            listOf("2", "GI pipe 40 NB medium class", "7306", "24", "Mtr", "412.00", "9,888.00"),
            listOf("3", "Welding electrode 3.15 mm E6013", "8311", "10", "Pkt", "545.00", "5,450.00"),
            listOf("", "make: Ador or equivalent"),
            listOf("", "(350 mm long)")
        )
        rows.forEachIndexed { r, cells -> cells.forEachIndexed { i, s -> text(x[i], 790f + r * 54, s) } }
        text(1330f, 1180f, "Sub Total"); text(1760f, 1180f, "28,313.00")
        text(1330f, 1234f, "CGST 9%"); text(1760f, 1234f, "2,548.17"); text(1330f, 1288f, "SGST 9%"); text(1760f, 1288f, "2,548.17")
        text(1330f, 1342f, "Grand Total", bold); text(1760f, 1342f, "33,409.34", bold)
    }.let { gray(it.bitmap) }

    // ── Realistic photos ────────────────────────────────────────

    /** Paper that is not flat: the middle bows towards the camera. */
    private fun curled(page: Mat, strength: Double): Mat {
        val mapX = Mat(page.size(), CvType.CV_32F)
        val mapY = Mat(page.size(), CvType.CV_32F)
        val rowX = FloatArray(page.cols()); val rowY = FloatArray(page.cols())
        for (y in 0 until page.rows()) {
            for (x in 0 until page.cols()) {
                val u = x.toDouble() / page.cols(); val v = y.toDouble() / page.rows()
                rowX[x] = (x + strength * 0.4 * page.cols() * sin(Math.PI * 2 * u) * 0.5).toFloat()
                rowY[x] = (y + strength * page.rows() * sin(Math.PI * u) * (0.4 + 0.6 * v)).toFloat()
            }
            mapX.put(y, 0, rowX); mapY.put(y, 0, rowY)
        }
        val out = Mat()
        Imgproc.remap(page, out, mapX, mapY, Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        mapX.release(); mapY.release(); page.release()
        return out
    }

    private class Shot(
        val name: String, val share: Double = 0.85, val angle: Double = 2.0, val slant: Double = 0.05, val desk: Double = 60.0,
        val curl: Double = 0.008, val blur: Double = 1.4, val noise: Double = 4.0, val light: Double = 1.0,
        val shade: Boolean = true, val sideways: Boolean = false, val width: Int = 3000
    )

    private val shots = listOf(
        Shot("flat_upload", share = 1.0, angle = 0.0, slant = 0.0, curl = 0.0, blur = 0.4, noise = 0.0, shade = false),
        Shot("hand"),
        Shot("hand_sideways", sideways = true, angle = -3.0),
        Shot("light_desk", desk = 165.0),
        Shot("curled", curl = 0.02, angle = -2.0),
        Shot("tilted", angle = 7.0, slant = 0.14),
        Shot("overflow", share = 1.08, angle = 1.0),
        Shot("whatsapp", width = 960, blur = 0.5),
        Shot("far", share = 0.45, blur = 1.0),
        Shot("dim_soft", light = 0.45, blur = 2.2, noise = 7.0)
    )

    private fun take(page: Mat, s: Shot): Mat {
        val sheet = if (s.curl > 0) curled(page, s.curl) else page
        val w0 = s.width; val h0 = w0 * 4 / 3
        val h = h0 * s.share; val w = h * sheet.cols() / sheet.rows(); val t = Math.toRadians(s.angle)
        val corners = listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0).map { (sx, sy) ->
            val x = sx * w / 2 * (1 + s.slant * sy); val y = sy * h / 2
            Point(w0 / 2 + x * Math.cos(t) - y * Math.sin(t), h0 / 2 + x * Math.sin(t) + y * Math.cos(t))
        }
        val from = MatOfPoint2f(Point(0.0, 0.0), Point(sheet.cols() - 1.0, 0.0), Point(sheet.cols() - 1.0, sheet.rows() - 1.0), Point(0.0, sheet.rows() - 1.0))
        Imgproc.GaussianBlur(sheet, sheet, Size(0.0, 0.0), max(0.3, 0.45 * sheet.rows() / h))
        val out = Mat()
        Imgproc.warpPerspective(sheet, out, Imgproc.getPerspectiveTransform(from, MatOfPoint2f(*corners.toTypedArray())), Size(w0.toDouble(), h0.toDouble()), Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, Scalar(s.desk))
        sheet.release()
        val f = Mat(); out.convertTo(f, CvType.CV_32F, s.light)
        if (s.shade) {
            val map = Mat(40, 30, CvType.CV_32F)
            for (y in 0 until 40) for (x in 0 until 30) map.put(y, x, 0.72 + 0.28 * x / 29.0 - 0.1 * y / 39.0)
            Imgproc.resize(map, map, f.size(), 0.0, 0.0, Imgproc.INTER_CUBIC)
            Core.multiply(f, map, f); map.release()
        }
        Imgproc.GaussianBlur(f, f, Size(0.0, 0.0), s.blur)
        if (s.noise > 0) { val n = Mat(f.size(), CvType.CV_32F); Core.setRNGSeed(11); Core.randn(n, 0.0, s.noise); Core.add(f, n, f); n.release() }
        f.convertTo(out, CvType.CV_8U); f.release()
        return out
    }

    private fun store(image: Mat, sideways: Boolean): File {
        if (sideways) Core.rotate(image, image, Core.ROTATE_90_COUNTERCLOCKWISE)
        val bitmap = Bitmap.createBitmap(image.cols(), image.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(image, bitmap); image.release()
        val file = files.newFile(".jpg"); images.save(bitmap, file); bitmap.recycle()
        if (sideways) ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        return file
    }

    @Test
    fun record() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val doc = args.getString("doc")!!
        val dir = File(context.cacheDir, "corpus").apply { mkdirs() }
        val out = File(dir, "$doc.jsonl").apply { writeText("") }

        val inputs: List<Pair<String, () -> File>> = if (doc == "photos") {
            listOf("1", "2").map { n -> "photo$n" to { files.newFile(".png").also { File(context.cacheDir, "po_photo$n.png").copyTo(it, true) } } }
        } else {
            shots.map { s ->
                s.name to {
                    store(take(when (doc) { "sample" -> sample(); "blocks" -> blocks(); "ruled" -> ruled(); else -> plainTable() }, s), s.sideways)
                }
            }
        }
        for ((name, make) in inputs) {
            val original = make()
            val processed = files.newFile("_clean.jpg")
            val issues = images.process(original, processed, crop = true)
            val preview = images.load(processed, 1000)
            File(dir, "${doc}_$name.jpg").outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG, 60, it) }
            for (reading in Reading.entries) {
                val t = SystemClock.elapsedRealtime()
                val page = reader.read(original, processed, 1, reading)
                out.appendText(JSONObject().put("doc", doc).put("shot", name).put("reading", reading.name)
                    .put("ms", SystemClock.elapsedRealtime() - t).put("issues", issues.toString()).put("size", "${preview.width}x${preview.height}")
                    .put("lines", JSONArray(page.lines.map { line ->
                        JSONArray(line.map { w -> JSONArray(listOf(w.text, w.box.left.toDouble(), w.box.top.toDouble(), w.box.right.toDouble(), w.box.bottom.toDouble(), w.confidence.toDouble())) })
                    })).toString() + "\n")
            }
        }
    }
}
