package com.example.jmd.features.invoice.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

const val PDF_MIME_TYPE = "application/pdf"

/** The phone's public Downloads folder. */
class DownloadsFolder(private val context: Context) {

    /** Never replaces an existing file; returns the name it was saved with, e.g. "Challan_7 (1).pdf". */
    suspend fun save(pdf: File): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveToMediaStore(pdf) else saveToFolder(pdf)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(pdf: File): String {
        val resolver = context.contentResolver

        val uri = try {
            insert(pdf.name)
        } catch (_: IllegalStateException) {
            // Android stops numbering duplicates after about 30
            insert("${pdf.nameWithoutExtension}_${System.currentTimeMillis()}.pdf")
        } ?: throw IOException("Downloads is not available")

        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot write $uri")
            output.use { pdf.inputStream().use { input -> input.copyTo(it) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }

        return resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: pdf.name
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insert(name: String): Uri? = context.contentResolver.insert(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
        ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, PDF_MIME_TYPE)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
    )

    /** Before Android 10. Needs WRITE_EXTERNAL_STORAGE. */
    @Suppress("DEPRECATION")
    private fun saveToFolder(pdf: File): String {
        val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Downloads is not available")

        // createNewFile() is false when the name is taken
        val target = generateSequence(0) { it + 1 }
            .map { File(folder, if (it == 0) pdf.name else "${pdf.nameWithoutExtension} ($it).pdf") }
            .first { it.createNewFile() }

        try {
            pdf.copyTo(target, overwrite = true)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(PDF_MIME_TYPE), null)
        return target.name
    }
}
