package com.example.jmd.features.poscan.extraction

import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.OcrWord
import kotlin.math.abs

/** A run of words with no column-sized gap in it. */
class Segment(val words: List<OcrWord>, val page: Int) {

    val box: OcrBox = words.map { it.box }.reduce(OcrBox::union)
    val text: String = words.joinToString(" ") { it.text }

    /** Builds a value from a character range of [text], scored by only the words it covers. */
    fun extract(range: IntRange, value: String, factor: Float = 1f): Extracted {

        var start = 0
        val covered = words.filter { word ->
            val wordRange = start until start + word.text.length
            start += word.text.length + 1
            wordRange.first <= range.last && wordRange.last >= range.first
        }.ifEmpty { words }

        return Extracted(
            value = value,
            // The weakest word decides: one bad digit makes the whole number wrong.
            confidence = covered.minOf { it.confidence } * factor,
            page = page,
            box = covered.map { it.box }.reduce(OcrBox::union),
            evidence = text
        )
    }

    fun extractAll(value: String = text, factor: Float = 1f) = extract(text.indices, value, factor)
}

/** Rebuilds visual rows from OCR words, so extraction does not rely on fixed positions. */
class PageLayout(page: OcrPage) {

    val number = page.number

    val rows: List<List<Segment>> = groupRows(
        page.lines.filter { it.isNotEmpty() }.flatMap { splitAtColumnGaps(it, page.number) }
    )

    val segments: List<Segment> = rows.flatten()

    fun rowOf(segment: Segment): Int = rows.indexOfFirst { segment in it }

    fun rightOf(segment: Segment): Segment? {
        val row = rows[rowOf(segment)]
        return row.getOrNull(row.indexOf(segment) + 1)
    }

    /** Nearest segment underneath that shares horizontal space. */
    fun below(segment: Segment, maxGapInHeights: Float = 3f): Segment? = segments
        .filter {
            it !== segment &&
                    it.box.centerY > segment.box.centerY + segment.box.height * 0.5f &&
                    it.box.overlapsHorizontally(segment.box) &&
                    it.box.top - segment.box.bottom < segment.box.height * maxGapInHeights
        }
        .minByOrNull { it.box.top }

    /**
     * Rows of a table, followed from cell to cell. On curved paper the end of a
     * row can lie as low as the start of the next one, so only neighbours that
     * are each other's nearest are joined.
     */
    fun linkedRows(cells: List<Segment>): List<List<Segment>> {

        fun isLevel(a: Segment, b: Segment) =
            abs(a.box.centerY - b.box.centerY) < minOf(a.box.height, b.box.height) * NEIGHBOUR_DROP

        val next = cells.associateWith { cell ->
            cells.filter { it.box.centerX > cell.box.right && isLevel(cell, it) }.minByOrNull { it.box.left }
        }
        val previous = cells.associateWith { cell ->
            cells.filter { it.box.centerX < cell.box.left && isLevel(cell, it) }.maxByOrNull { it.box.right }
        }
        fun linked(cell: Segment) = next[cell]?.takeIf { previous[it] === cell }

        return cells.filter { cell -> previous[cell]?.let { linked(it) === cell } != true }
            .map { first -> generateSequence(first, ::linked).toList() }
            .sortedBy { it.first().box.centerY }
    }

    private fun splitAtColumnGaps(line: List<OcrWord>, page: Int): List<Segment> {

        val sorted = line.sortedBy { it.box.left }
        val height = sorted.map { it.box.height }.sorted()[sorted.size / 2]
        val runs = mutableListOf(mutableListOf(sorted.first()))

        sorted.zipWithNext { previous, next ->
            if (next.box.left - previous.box.right > height * COLUMN_GAP) runs.add(mutableListOf())
            runs.last().add(next)
        }

        return runs.map { Segment(it, page) }
    }

    private fun groupRows(segments: List<Segment>): List<List<Segment>> {

        val rows = mutableListOf<MutableList<Segment>>()

        segments.sortedBy { it.box.centerY }.forEach { segment ->

            val row = rows.lastOrNull()?.takeIf { row ->
                // Compared with the closest neighbour, so slight skew does not break rows.
                val nearest = row.minBy { abs(it.box.centerX - segment.box.centerX) }
                abs(nearest.box.centerY - segment.box.centerY) <
                        minOf(nearest.box.height, segment.box.height) * 0.5f
            }

            if (row != null) row.add(segment) else rows.add(mutableListOf(segment))
        }

        return rows.map { row -> row.sortedBy { it.box.left } }
    }

    private companion object {
        const val COLUMN_GAP = 1.8f
        const val NEIGHBOUR_DROP = 0.7f
    }
}
