package com.example.jmd.features.invoice

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.export.DocumentExportViewModel
import com.example.jmd.features.invoice.export.DocumentPdfExporter
import com.example.jmd.features.invoice.export.DocumentType
import com.example.jmd.features.invoice.export.DownloadsFolder
import com.example.jmd.features.invoice.export.ExportDocument
import com.example.jmd.features.invoice.export.ExportEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Makes real PDFs with the phone's WebView. They stay in files/pdf-test to be looked at. */
@RunWith(AndroidJUnit4::class)
class DocumentPdfTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val exporter = DocumentPdfExporter(context)

    private fun document(type: DocumentType, itemCount: Int): ExportDocument {
        val request = InvoiceMapper.toRequestFromDB(bill(itemCount))
        val html = when (type) {
            DocumentType.TAX_INVOICE -> InvoiceHtmlGenerator().generate(context, request)
            DocumentType.CHALLAN -> ChallanHtmlGenerator().generate(context, request)
            DocumentType.GUARANTEE -> GuaranteeHtmlGenerator().generate(context, request)
        }
        return ExportDocument(type, "PDF/TEST/$itemCount", html)
    }

    private fun bill(itemCount: Int) = InvoiceWithFullData(
        invoice = InvoiceEntity(
            id = 1, invoiceNumber = "PDF/TEST/$itemCount", invoiceDate = "1/7/2025",
            challanNumber = "PDF/TEST/$itemCount", challanDate = "1/7/2025",
            poNumber = "4500118", poDate = "19/6/2025", transportation = "By Road", weightApprox = "250 KG",
            customerId = 1, consigneeId = 1, selectedTax = 18, subtotal = 1000.0, tax = 180.0, taxType = "CGST_SGST",
            isRoundOffEnabled = false, roundOffAmount = 0.0, total = 1180.0
        ),
        customer = CustomerEntity(
            1, "Test Traders Private Limited", "9876543210", "12/34 Industrial Area, Kanpur - 208001",
            "09AAACJ1234A1Z9", "09", "Uttar Pradesh"
        ),
        consignee = ConsigneeEntity(1, "Test Stores Depot", "9876543210", "Station Road, Patna - 800001", "", "10", "Bihar"),
        items = (1..itemCount).map {
            InvoiceItemEntity(it, 1, "Item $it: MS Angle 40 x 40 x 5 mm, galvanised, as per drawing", 10.0, 100.0, "NOS", "7216")
        },
        charges = emptyList()
    )

    /** Renders every page and returns the share of its height that has something on it. */
    private fun pageFill(pdf: File): List<Float> =
        PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            (0 until renderer.pageCount).map { index ->
                renderer.openPage(index).use { page ->
                    assertEquals("A4 width", 595f, page.width.toFloat(), 1f)
                    assertEquals("A4 height", 842f, page.height.toFloat(), 1f)

                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val usedRows = (0 until bitmap.height).filter { y ->
                        (0 until bitmap.width).any { x -> bitmap.getPixel(x, y) != Color.WHITE }
                    }
                    if (usedRows.isEmpty()) 0f else (usedRows.last() - usedRows.first()) / bitmap.height.toFloat()
                }
            }
        }

    private fun check(type: DocumentType, itemCount: Int): List<Float> = runBlocking {
        val pdf = exporter.createPdf(document(type, itemCount))
        val kept = File(context.filesDir, "pdf-test/${type.filePrefix}_$itemCount.pdf")
        pdf.copyTo(kept, overwrite = true)
        exporter.delete(pdf)
        pageFill(kept).also { fill ->
            assertTrue("blank page in $type $itemCount: $fill", fill.all { it > 0.02f })
        }
    }

    @Test
    fun normalDocumentsAreOneA4Page() = DocumentType.entries.forEach {
        assertEquals("$it", 1, check(it, itemCount = 3).size)
    }

    @Test
    fun longDocumentsContinueOnMorePages() {
        listOf(DocumentType.TAX_INVOICE, DocumentType.CHALLAN).forEach { type ->
            listOf(24, 40, 80).forEach { itemCount ->
                val fill = check(type, itemCount)
                assertTrue("$type $itemCount: $fill", fill.size > 1 || itemCount == 24)
                // Every page but the last is used to the end
                assertTrue("gap in $type $itemCount: $fill", fill.dropLast(1).all { it > 0.85f })
            }
        }
    }

    @Test
    fun downloadAllSavesThreeA4Pdfs() = runBlocking {
        val viewModel = DocumentExportViewModel(ApplicationProvider.getApplicationContext())
        val resolver = context.contentResolver
        val where = "${MediaStore.Downloads.DISPLAY_NAME} LIKE '%PDF-TEST-30%'"
        try {
            repeat(3) { viewModel.downloadAll { DocumentType.entries.map { document(it, itemCount = 30) } } }
            assertEquals(ExportEvent.Message(UiText(R.string.download_all_done)), viewModel.events.first())

            val pages = mutableMapOf<String, Int>()
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME), where, null, null
            )!!.use {
                while (it.moveToNext()) {
                    val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, it.getLong(0))
                    val copy = File(context.cacheDir, "download-all.pdf")
                    resolver.openInputStream(uri)!!.use { input -> copy.outputStream().use(input::copyTo) }
                    pages[it.getString(1)] = pageFill(copy).size
                    copy.delete()
                }
            }
            assertEquals(
                mapOf(
                    "Tax_Invoice_PDF-TEST-30.pdf" to 2,
                    "Challan_PDF-TEST-30.pdf" to 1,
                    "Guarantee_PDF-TEST-30.pdf" to 1
                ),
                pages
            )
        } finally {
            resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, where, null)
        }
    }

    @Test
    fun aDownloadNeverReplacesAnEarlierOne() = runBlocking {
        val pdf = exporter.createPdf(document(DocumentType.CHALLAN, 1))
        assertEquals("Challan_PDF-TEST-1.pdf", pdf.name)

        val downloads = DownloadsFolder(context)
        val names = listOf(downloads.save(pdf), downloads.save(pdf))
        try {
            assertNotEquals(names[0], names[1])
            names.forEach { name ->
                context.contentResolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Downloads.SIZE, MediaStore.Downloads.MIME_TYPE),
                    "${MediaStore.Downloads.DISPLAY_NAME} = ?", arrayOf(name), null
                )!!.use {
                    assertTrue(name, it.moveToFirst())
                    assertEquals(pdf.length(), it.getLong(0))
                    assertEquals("application/pdf", it.getString(1))
                }
            }
        } finally {
            names.forEach {
                context.contentResolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, "${MediaStore.Downloads.DISPLAY_NAME} = ?", arrayOf(it)
                )
            }
            exporter.delete(pdf)
        }
    }
}
