package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus

/**
 * Finds a value by its label, wherever the label is on the page: on the same
 * line, in the cell to the right, or in the cell underneath.
 */
class LabelExtractor(private val layouts: List<PageLayout>) {

    fun find(label: Regex, value: Regex, parse: (String) -> String? = { it }): Extracted? =
        layouts.flatMap { layout ->
            layout.segments.mapNotNull { at(layout, it, label, value, parse) }
        }.maxByOrNull { it.confidence }

    fun at(
        layout: PageLayout,
        segment: Segment,
        label: Regex,
        value: Regex,
        parse: (String) -> String? = { it }
    ): Extracted? = label.findAll(segment.text).firstNotNullOfOrNull { match ->

        val rest = match.range.last + 1

        read(segment, rest, value, parse, 1f)
            ?: if (segment.text.drop(rest).count(Char::isLetterOrDigit) > 1) {
                null
            } else {
                layout.rightOf(segment)?.let { read(it, 0, value, parse, 0.95f) }
                    ?: layout.below(segment)?.let { read(it, 0, value, parse, 0.9f) }
            }
    }

    private fun read(
        segment: Segment,
        from: Int,
        value: Regex,
        parse: (String) -> String?,
        factor: Float
    ): Extracted? {

        // The value must directly follow its label; only punctuation may sit between them.
        val start = (from until segment.text.length)
            .firstOrNull { segment.text[it] !in SEPARATORS } ?: return null

        // A colon can be read as a character of its own: "P.O.No.t 53255358100368".
        val afterStray = STRAY.matchAt(segment.text, start)?.let { it.range.last + 1 }

        val match = listOfNotNull(start, afterStray)
            .firstNotNullOfOrNull { at -> value.find(segment.text, at)?.takeIf { it.range.first == at } } ?: return null
        val group = match.groups.drop(1).firstOrNull { it != null }
        val raw = group?.value ?: match.value

        val parsed = parse(raw.trim()) ?: return null
        val found = segment.extract(group?.range ?: match.range, parsed, factor)

        return if (PoValues.number(parsed) != null && PoValues.isUnclear(raw)) {
            found.flag(FieldStatus.REVIEW, UNCLEAR_FIGURE)
        } else {
            found
        }
    }

    companion object {
        val UNCLEAR_FIGURE = UiText(R.string.review_note_digit_unclear)

        private val STRAY = Regex("""[A-Za-z8]\s+""")
        private const val SEPARATORS = " :-–=.#"
    }
}
