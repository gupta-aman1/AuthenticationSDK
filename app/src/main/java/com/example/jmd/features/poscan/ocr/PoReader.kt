package com.example.jmd.features.poscan.ocr

import android.util.Log
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.extraction.PoExtractor
import com.example.jmd.features.poscan.extraction.ReadingReconciler
import jakarta.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class PageFiles(val original: File, val processed: File)

/** @property pages the clearest reading of each page */
class PoReading(val document: PoDocument, val pages: List<OcrPage>)

/**
 * Reads a PO, then reads it again from differently treated images until the
 * important values agree. One reading alone cannot reveal a dropped digit.
 */
class PoReader @Inject constructor(
    private val reader: PageReader,
    private val extractor: PoExtractor
) {

    /** @param onProgress page number, and whether this is a repeat check */
    suspend fun read(files: List<PageFiles>, onProgress: (page: Int, isChecking: Boolean) -> Unit): PoReading {

        val started = TimeSource.Monotonic.markNow()
        val passes = mutableListOf<List<OcrPage>>()
        val documents = mutableListOf<PoDocument>()

        for (reading in Reading.entries) {
            val readingStarted = TimeSource.Monotonic.markNow()
            try {
                passes += files.mapIndexed { index, file ->
                    onProgress(index + 1, passes.isNotEmpty())
                    reader.read(file.original, file.processed, index + 1, reading)
                }
            } catch (e: Exception) {
                // A failed repeat must not lose what was already read; a cancelled scan must stop.
                val isCancelled = e is CancellationException && e !is TimeoutCancellationException
                if (passes.isEmpty() || isCancelled) throw e
                break
            }

            documents += extractor.read(passes.last())
            report("$reading ${readingStarted.elapsedNow().inWholeMilliseconds} ms", passes.last(), documents.last())
            if (ReadingReconciler.isSettled(documents) || started.elapsedNow() > TIME_FOR_CHECKS) break
        }

        val document = extractor.combine(documents, files.size)
        report("RESULT ${started.elapsedNow().inWholeMilliseconds} ms", passes.last(), document)

        return PoReading(
            document = document,
            pages = files.indices.map { index ->
                // Total confidence favours the version with more words, not just a few clear ones.
                passes.map { it[index] }.maxBy { page -> page.words.sumOf { it.confidence.toDouble() } }
            }
        )
    }

    /**
     * Shows where a value got lost, without showing the PO's content. Off by default;
     * turned on with "adb shell setprop log.tag.PoScan DEBUG".
     */
    private fun report(step: String, pages: List<OcrPage>, document: PoDocument) {

        if (!Log.isLoggable(TAG, Log.DEBUG)) return

        fun state(name: String, value: Extracted?) =
            if (value == null) "$name=MISSING" else "$name=${value.status} ${PageReader.percent(value.confidence)}%"

        val text = pages.joinToString { "${it.words.size} words ${PageReader.percent(it.meanConfidence)}%" }
        val items = document.items.joinToString("; ") { item ->
            listOf(
                state("description", item.description), state("code", item.code), state("quantity", item.quantity),
                state("unit", item.unit), state("rate", item.rate), state("amount", item.amount)
            ).joinToString()
        }
        Log.d(TAG, "$step | $text | ${state("poNumber", document.fields[PoField.PO_NUMBER])} | ${document.items.size} items: $items")
    }

    private companion object {
        const val TAG = "PoScan"

        /** No further check is started after this, which bounds the work on slow phones and long POs. */
        val TIME_FOR_CHECKS = 30.seconds
    }
}
