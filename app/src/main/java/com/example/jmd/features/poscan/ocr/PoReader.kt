package com.example.jmd.features.poscan.ocr

import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoDocument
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
            if (ReadingReconciler.isSettled(documents) || started.elapsedNow() > TIME_FOR_CHECKS) break
        }

        return PoReading(
            document = extractor.combine(documents, files.size),
            pages = files.indices.map { index ->
                // Total confidence favours the version with more words, not just a few clear ones.
                passes.map { it[index] }.maxBy { page -> page.words.sumOf { it.confidence.toDouble() } }
            }
        )
    }

    private companion object {
        /** No further check is started after this, which bounds the work on slow phones and long POs. */
        val TIME_FOR_CHECKS = 30.seconds
    }
}
