package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.SellerIdentity
import java.util.Locale
import kotlin.math.abs

/** Reads the name of the organisation that issued the PO from the heading above the address blocks. */
class OrganisationExtractor(private val layouts: List<PageLayout>) {

    /** @param sender name read from the "From" block, used only when the heading gives nothing */
    fun find(sender: Extracted?): Extracted? {

        val names = layouts.firstOrNull()?.let(::inHeading).orEmpty()
            .distinctBy { it.value.uppercase(Locale.ENGLISH).filter(Char::isLetterOrDigit) }

        // "Ministry of Railways" above "NORTHERN RAILWAY" is the parent, not the buyer.
        val specific = names.filterNot { UMBRELLA.containsMatchIn(it.value) }.ifEmpty { names }

        val found = specific.firstOrNull()
            ?: return sender?.takeIf { isName(it.value) }
                ?.flag(FieldStatus.REVIEW, UiText(R.string.review_note_heading_unclear))

        return if (specific.size == 1) found
        else found.flag(FieldStatus.REVIEW, UiText(R.string.review_note_many_organisations))
    }

    private fun inHeading(layout: PageLayout): List<Extracted> {

        val addresses = layout.rows.indexOfFirst { row ->
            row.any { PartyExtractor.ANY_PARTY.containsMatchIn(it.text) }
        }
        val heading = layout.rows
            .take(if (addresses < 0) MAX_ROWS else minOf(addresses, MAX_ROWS))
            .flatten()
            .filterNot { ':' in it.text || DOCUMENT_TEXT.containsMatchIn(it.text) }

        return heading.filter { isName(it.text) }.map { line -> withWrappedLines(line, heading) }
    }

    /** Joins names printed over two lines, such as "NORTH CENTRAL" above "RAILWAY". */
    private fun withWrappedLines(line: Segment, heading: List<Segment>): Extracted {

        val neighbours = heading.filter { it !== line && !isName(it.text) && isSameHeading(it, line) }
        val above = neighbours.lastOrNull { it.box.centerY < line.box.centerY }
        val below = neighbours.firstOrNull { it.box.centerY > line.box.centerY }
            ?.takeIf { TO_BE_CONTINUED.containsMatchIn(line.text) }

        val lines = listOfNotNull(above, line, below)

        val name = line.extractAll(lines.joinToString(" ") { it.text }.trim(' ', ',', '.', '-', '|'))
            .withConfidence(lines.minOf { it.extractAll().confidence })
            .copy(
                box = lines.map { it.box }.reduce(OcrBox::union),
                evidence = lines.joinToString("\n") { it.text }
            )

        // The line above might also be a slogan, unless this line cannot stand alone.
        return if (above != null && !CANNOT_STAND_ALONE.containsMatchIn(line.text)) {
            name.flag(FieldStatus.REVIEW, UiText(R.string.review_note_two_lines))
        } else {
            name
        }
    }

    private fun isName(text: String) =
        NAME.containsMatchIn(text) && !OFFICE.containsMatchIn(text) && !SellerIdentity.matches(text, null)

    /** Printed directly above or below, in the same size. */
    private fun isSameHeading(a: Segment, b: Segment): Boolean {
        val height = minOf(a.box.height, b.box.height)
        val gap = maxOf(a.box.top, b.box.top) - minOf(a.box.bottom, b.box.bottom)
        return a.box.overlapsHorizontally(b.box) && gap < height &&
                abs(a.box.centerY - b.box.centerY) > height * 0.5f &&
                abs(a.box.height - b.box.height) < height * 0.3f &&
                a.text.none(Char::isDigit)
    }

    private companion object {

        const val MAX_ROWS = 6

        fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

        /** Words that mark a line as an organisation. The name itself is always taken as printed. */
        const val KIND =
            """(?:Railways?|Rail|Metro|Ltd|Limited|Pvt|LLP|Corporation|Corpn|Company|Industries|Enterprises?|Works|Factory|Authority|Board|Department|Ministry|Government|Nigam|Municipal|University|Institute|Hospital|Refinery|Fabricators|Engineers|Traders)"""

        val NAME = regex("""\b$KIND\b""")
        val CANNOT_STAND_ALONE = regex("""^(?:\W*$KIND\b\W*)+$|^(?:of|and|&)\s""")
        val TO_BE_CONTINUED = regex("""(?:\b(?:of|and)|&|,|-)\s*$""")
        val UMBRELLA = regex("""^(?:Government\b|Govt\b|Ministry\b|Indian\s+Railways?$)""")
        val OFFICE = regex("""^(?:Office\s+of|O/o)\b""")
        val DOCUMENT_TEXT = regex(
            """\b(?:Purchase\s+Order|Work\s+Order|P\.?\s?O\.?\s*No|Tender|Page|Date|Signature|Original|Duplicate|Copy)\b"""
        )
    }
}
