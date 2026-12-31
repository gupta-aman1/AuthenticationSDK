package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoField
import java.util.Locale

/**
 * Reads the signer's name and designation from the printed signature block.
 * This is printed text only: it does not prove the signature is genuine.
 */
class SignatureExtractor(private val layouts: List<PageLayout>, private val labels: LabelExtractor) {

    private class Signature(val name: Extracted?, val designation: Extracted?)

    fun extract(): Map<PoField, Extracted> {

        val signatures = layouts.flatMap { layout -> layout.segments.mapNotNull { read(layout, it) } }

        // A signature is often printed twice; the one with a designation is the fuller form.
        val best = signatures.maxByOrNull {
            (if (it.designation != null) 1f else 0f) + (it.name?.confidence ?: 0f)
        }
        val designations = signatures.mapNotNull { it.designation }
            .distinctBy { it.value.uppercase(Locale.ENGLISH) }

        return buildMap {
            best?.name?.let { put(PoField.SIGNED_BY, it) }
            best?.designation?.let {
                put(
                    PoField.SIGNER_DESIGNATION,
                    if (designations.size == 1) it
                    else it.flag(FieldStatus.REVIEW, UiText(R.string.review_note_many_designations))
                )
            }
            labels.find(regex("""^Date\b"""), regex("""\d{4}\.\d{2}\.\d{2}"""), PoValues::date)
                ?.let { put(PoField.SIGNATURE_DATE, it) }
        }
    }

    private fun read(layout: PageLayout, segment: Segment): Signature? {

        val label = SIGNED_BY.find(segment.text) ?: return null

        val following = generateSequence(layout.below(segment, 1.5f)) { layout.below(it, 1.5f) }
            .take(MAX_LINES)
            .takeWhile { !END.containsMatchIn(it.text) }
            // The signer's email is printed under the designation and is not part of it.
            .filterNot { EMAIL.containsMatchIn(it.text) && it.text.replace(EMAIL, "").none(Char::isLetter) }
            .toList()
        val used = listOf(segment) + following

        // "for Dy.CMM/..." names the office signed for, not the signer.
        val lines = (listOf(segment.text.drop(label.range.last + 1)) + following.map { it.text })
            .map { it.replace(EMAIL, "").replace(SIGNED_FOR, "").trim(' ', ':') }
            .filter { it.any(Char::isLetter) }
        if (lines.isEmpty()) return null

        fun value(text: String) = segment.extractAll(text)
            .copy(evidence = used.joinToString("\n") { it.text })
            .withConfidence(used.minOf { it.extractAll().confidence })

        val (name, designation) = split(lines)

        return Signature(
            name = name.takeIf { it.isNotBlank() }?.let(::value),
            designation = designation?.let {
                if (DESIGNATION.matches(it)) value(it)
                else value(it).flag(FieldStatus.REVIEW, UiText(R.string.review_note_not_designation))
            }
        )
    }

    /** Name and designation; the designation is null when none is printed. */
    private fun split(lines: List<String>): Pair<String, String?> {

        val text = lines.joinToString(" ")
        val last = lines.last().trim(*EDGES)

        // "NAME, AMM"
        text.substringAfterLast(',', "").replace(Regex("""\s+\d+$"""), "").trim(*EDGES)
            .takeIf { it.any(Char::isLetter) }
            ?.let { return text.substringBefore(',').trim() to it }

        // A designation on a line of its own
        if (lines.size > 1 && DESIGNATION.matches(last)) {
            return lines.dropLast(1).joinToString(" ").trim(' ', ',') to last
        }

        // "NAME AMM", where the comma was not printed or not read
        AFTER_NAME.matchEntire(text.trim())?.let {
            return it.groupValues[1].trim() to it.groupValues[2].trim(*EDGES)
        }

        return text.trim(' ', ',') to null
    }

    private companion object {

        const val MAX_LINES = 3
        val EDGES = charArrayOf(' ', '.', ',', '(', ')')

        fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

        val SIGNED_BY = regex("""\b(?:Digita\w*|Electronica\w*)\s*signed\s*by\b""")

        // "tor" is a common misreading of "for".
        val END = regex("""^(?:Date|Reason|Location|[ft]or\b|\d)""")

        /** Also when OCR adds spaces around the "@" or loses it. */
        val EMAIL = regex("""(?:E-?mail\s*:?\s*)?(?:\S*\s?[@©].*|\S*(?:railnet|\.\s?(?:gov|nic|com|co|org)\b).*)$""")
        val SIGNED_FOR = regex("""\s[ft]or\s+(?:Dy|and|the|on|\w?CMM|GM)\b.*$""")

        /**
         * How designations are usually written. This only decides whether the user
         * is asked to check the value; the printed text is used either way.
         */
        const val RANK =
            """(?:(?:Dy|Sr|Jr|Asst|Addl|Deputy|Senior|Junior|Assistant|Additional|Chief|Principal|General|Executive|Divisional|Section|Regional|Joint|Works|Stores?|Materials?|Purchase|Depot|Electrical|Mechanical|Civil|Commercial|Finance|Accounts|Project|Site)\b\.?\s*)"""
        const val TITLE =
            """(?:P?CMM|[ASD]MM|C?GM|[AD]GM|SSE|JE|SE|A?EE|AE|XEN|[ACDS]ME|A?DEN|A?DRM|C?WM|COS|SSO|AAO|SPO|CMD|CEO|CFO|COO|MD|VP|Manager|Engineer|Officer|Director|Superintendent|Controller|Secretary|President|Executive|Head|Proprietor|Partner)\b"""
        const val PLACE = """(?:\s*[/\-(]\s*[A-Z&][A-Z0-9/&.\- ]*\)?)?"""

        val DESIGNATION = regex("""$RANK*$TITLE$PLACE""")
        val AFTER_NAME = regex("""(.{3,}?)[\s.;(\-]+($RANK*$TITLE$PLACE)\)?""")
    }
}
