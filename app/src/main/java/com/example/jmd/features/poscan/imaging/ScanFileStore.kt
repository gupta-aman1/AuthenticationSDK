package com.example.jmd.features.poscan.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.core.localization.UiText
import com.example.jmd.R
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

/** A problem with a chosen file, worded for the user. */
class ImportException(val text: UiText) : IOException("The chosen file cannot be used")

/**
 * Private storage for one scan. Files live in no-backup app storage, so POs
 * are not visible to other apps and never leave the phone through backups.
 */
class ScanFileStore @Inject constructor(@ApplicationContext private val context: Context) {

    private val folder: File by lazy {
        File(root(context), UUID.randomUUID().toString()).apply { mkdirs() }
    }

    fun newFile(suffix: String): File = File(folder, "${UUID.randomUUID()}$suffix")

    fun clear() {
        folder.deleteRecursively()
    }

    /** Copies an image or PDF into private storage and returns one image file per page. */
    fun import(uri: Uri, maxPages: Int): List<File> {

        val copy = newFile(".import")

        try {
            copyLimited(uri, copy)

            // The content decides the type; a file name or MIME type can be wrong.
            return when (kindOf(copy)) {
                Kind.PDF -> renderPdf(copy, maxPages)
                Kind.IMAGE -> listOf(newFile(".jpg").also { copy.copyTo(it) })
                Kind.OTHER -> throw ImportException(UiText(R.string.scan_error_file_type))
            }
        } finally {
            copy.delete()
        }
    }

    private fun copyLimited(uri: Uri, target: File) {

        val input = try {
            context.contentResolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        } ?: throw ImportException(UiText(R.string.scan_error_file_open))

        input.use { source ->
            target.outputStream().use { sink ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = source.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) throw ImportException(UiText(R.string.scan_error_file_size))
                    sink.write(buffer, 0, read)
                }
            }
        }
    }

    private enum class Kind { PDF, IMAGE, OTHER }

    private fun kindOf(file: File): Kind {

        val head = ByteArray(12)
        val size = file.inputStream().use { it.read(head) }
        if (size < head.size) return Kind.OTHER

        val text = String(head, Charsets.ISO_8859_1)

        return when {
            text.startsWith("%PDF-") -> Kind.PDF
            text.startsWith("\u00FF\u00D8\u00FF") -> Kind.IMAGE
            text.startsWith("\u0089PNG") -> Kind.IMAGE
            text.startsWith("RIFF") && text.endsWith("WEBP") -> Kind.IMAGE
            else -> Kind.OTHER
        }
    }

    private fun renderPdf(file: File, maxPages: Int): List<File> = try {

        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->

                if (renderer.pageCount > maxPages) {
                    throw ImportException(UiText(R.string.scan_error_pdf_pages, renderer.pageCount, maxPages))
                }

                (0 until renderer.pageCount).map { index ->
                    renderer.openPage(index).use { page ->

                        val scale = PDF_LONG_SIDE / maxOf(page.width, page.height).toFloat()
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        // PDF pages are transparent until painted.
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                        newFile(".jpg").also { target ->
                            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
    } catch (e: ImportException) {
        throw e
    } catch (_: SecurityException) {
        throw ImportException(UiText(R.string.scan_error_pdf_password))
    } catch (_: Exception) {
        throw ImportException(UiText(R.string.scan_error_pdf_damaged))
    }

    companion object {
        private const val MAX_BYTES = 25L * 1024 * 1024
        private const val PDF_LONG_SIDE = 2800

        private fun root(context: Context) = File(context.noBackupFilesDir, "po_scans")

        /**
         * Removes scans left behind if the app was killed. The folders are
         * listed first, so a scan started meanwhile is never deleted.
         */
        fun clearLeftovers(context: Context) {
            val leftovers = root(context).listFiles().orEmpty()
            if (leftovers.isNotEmpty()) {
                thread { leftovers.forEach { it.deleteRecursively() } }
            }
        }
    }
}
