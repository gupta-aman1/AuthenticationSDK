package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.domain.PoParty
import kotlin.math.abs

/**
 * Reads supplier, buyer and consignee blocks.
 *
 * A PO is written by the buyer to the supplier, so "To" is the supplier and
 * "From" is the buyer. The consignee is only taken from its own label; it is
 * never assumed to be the buyer.
 *
 * @param states state name to GST state code
 */
class PartyExtractor(
    private val layouts: List<PageLayout>,
    private val states: List<Pair<String, String>>
) {

    fun supplier(): PoParty = find(SUPPLIER)

    fun consignee(): PoParty = find(CONSIGNEE)

    /** The "From" section alone when the PO has one; other buyer labels only when it has none. */
    fun buyer(): PoParty {
        val hasFrom = layouts.any { layout -> layout.segments.any { FROM.containsMatchIn(it.text) } }
        return find(if (hasFrom) FROM else BUYER).takeIf { it.name != null } ?: PoParty(name = letterhead())
    }

    private fun find(label: Regex): PoParty = layouts
        .flatMap { layout ->
            layout.segments
                .filter { label.containsMatchIn(it.text) }
                .map { found ->
                    val lines = blockLines(layout, found, label)
                    if (CONSIGNEE_COLUMN.matches(found.text)) consigneeCell(layout, found, lines)
                    else parse(lines, isBuyer = label === FROM || label === BUYER)
                }
        }
        .filter { it.name != null }
        .maxByOrNull { party ->
            listOf(party.address, party.gstin, party.phone, party.pin).count { it != null }
        } ?: PoParty()

    /**
     * A "Consignee" table column names an office over several lines ("SENIOR SECTION", "ENGINEER (C&W)",
     * "PORBUNDAR"), so all of it is the name. With a PIN code or GSTIN it is an ordinary address block.
     */
    private fun consigneeCell(layout: PageLayout, label: Segment, lines: List<Segment>): PoParty {

        val party = parse(lines)
        if (party.pin != null || party.gstin != null) return party

        val cell = firstTableRow(layout, label, lines).filterNot { NON_ADDRESS.containsMatchIn(it.text) }
            .ifEmpty { return party }

        return party.copy(
            name = joined(cell).copy(value = cell.joinToString(" ") { it.text.trim() }.trim(' ', ',', '.', ':')),
            address = null
        )
    }

    /** With several consignees, each has a serial number ("001") beside the middle of its cell. */
    private fun firstTableRow(layout: PageLayout, label: Segment, lines: List<Segment>): List<Segment> {

        if (lines.isEmpty()) return lines
        val height = label.box.height

        val numbers = layout.segments.filter {
            TABLE_SERIAL.matches(it.text) && it.box.left > label.box.right &&
                    it.box.centerY > lines.first().box.top - height && it.box.centerY < lines.last().box.bottom + height
        }
        val column = numbers.minByOrNull { it.box.left } ?: return lines
        val serials = numbers.filter { it.box.overlapsHorizontally(column.box) }.sortedBy { it.box.centerY }

        return lines.filter { line -> serials.minBy { abs(it.box.centerY - line.box.centerY) } === serials.first() }
    }

    /** Lines that belong to the label's own column, top to bottom. */
    private fun blockLines(layout: PageLayout, label: Segment, pattern: Regex): List<Segment> {

        val rowIndex = layout.rowOf(label)
        val row = layout.rows[rowIndex]
        val position = row.indexOf(label)
        val height = label.box.height

        val previous = row.getOrNull(position - 1)
        // "From" stands beside the supplier's address, which must stay out even when "To" was not
        // recognised or ended up on another row.
        val isFrom = pattern === FROM
        val left = when {
            isFrom -> label.box.left - height * 0.5f
            previous == null -> 0f
            ANY_PARTY.containsMatchIn(previous.text) -> label.box.left - height * 0.5f
            else -> previous.box.right
        }
        // Table headers can be centred at slightly different heights, so nearby rows count too.
        val right = layout.segments
            .filter {
                it.box.left >= label.box.right &&
                        abs(it.box.centerY - label.box.centerY) < height * 1.5f
            }
            .minOfOrNull { it.box.left - height * 0.3f } ?: Float.MAX_VALUE

        val lines = mutableListOf<Segment>()

        val labelLength = pattern.find(label.text)!!.range.last + 1
        wordsFrom(label, labelLength).takeIf { it.isNotEmpty() }
            ?.let { lines.add(Segment(it, label.page)) }

        var lastBottom = label.box.bottom

        for (next in layout.rows.drop(rowIndex + 1)) {

            val words = next.flatMap { it.words }
                .filter { it.box.centerX > left && it.box.centerX < right }
                .let { if (isFrom) withoutStamp(it, label) else it }
            if (words.isEmpty()) continue

            val line = Segment(words, label.page)
            val allowedGap = height * if (lines.isEmpty()) FIRST_GAP else LINE_GAP

            if (line.box.top - lastBottom > allowedGap) break
            if (SECTION_START.containsMatchIn(line.text) || ANY_PARTY.containsMatchIn(line.text)) break

            // A sentence running across the columns also ends the block.
            val end = if (isFrom) line.box.right else right
            val crossing = next.filter { it.box.right > left && it.box.left < end }
            if (crossing.any { SECTION_START.containsMatchIn(it.text) }) break

            lines.add(line)
            lastBottom = line.box.bottom
            if (lines.size == MAX_LINES) break
        }

        return lines
    }

    /** Drops the signature stamp, which is printed to the right of the "From" section. */
    private fun withoutStamp(words: List<OcrWord>, label: Segment): List<OcrWord> {

        val height = label.box.height
        val first = words.firstOrNull()?.takeIf { it.box.left < label.box.left + height * MAX_INDENT }
            ?: return emptyList()

        val end = words.zipWithNext().firstOrNull { (a, b) -> b.box.left - a.box.right > height * STAMP_GAP }
            ?.first?.box?.right ?: Float.MAX_VALUE

        return words.filter { it === first || it.box.right <= end }
    }

    private fun wordsFrom(segment: Segment, offset: Int): List<OcrWord> {
        var start = 0
        return segment.words.filter { word ->
            val keep = start >= offset && word.text.any(Char::isLetterOrDigit)
            start += word.text.length + 1
            keep
        }
    }

    /** @param isBuyer the state is looked up by the buyer's PIN code, so a misread one is repaired */
    private fun parse(lines: List<Segment>, isBuyer: Boolean = false): PoParty {

        val body = lines.filterNot {
            NON_ADDRESS.containsMatchIn(it.text) || PoValues.GSTIN.containsMatchIn(it.text)
        }

        // An "Office of ..." line names a department; prefer the organisation under it.
        val nameLine = body.firstOrNull()?.let { first ->
            if (OFFICE.containsMatchIn(first.text)) {
                body.firstOrNull { ORGANISATION.containsMatchIn(it.text) } ?: first
            } else {
                first
            }
        }

        val addressLines = body.filter { it !== nameLine }

        val gstin = match(lines, PoValues.GSTIN)?.let {
            if (PoValues.isValidGstin(it.value)) it
            else it.flag(FieldStatus.INVALID, UiText(R.string.review_note_gstin_check))
        }

        return PoParty(
            name = nameLine?.let { it.extractAll(it.text.trim(' ', ',', '.', ':')) },
            address = addressLines.takeIf { it.isNotEmpty() }?.let(::joined),
            city = cityOfPin(body, isBuyer) ?: city(addressLines)?.flag(FieldStatus.REVIEW, UiText(R.string.review_note_city_no_pin)),
            state = state(addressLines, gstin),
            pin = pin(body, lines, isBuyer),
            gstin = gstin,
            phone = match(lines, PHONE),
            email = match(lines, EMAIL)
        )
    }

    private fun pin(body: List<Segment>, lines: List<Segment>, repair: Boolean): Extracted? {

        // Also on the same line as the phone or email: "400001 Ph.: 02260000001".
        val texts = body.map { it to it.text } + lines.mapNotNull { line ->
            NON_ADDRESS.find(line.text)?.let { line to line.text.take(it.range.first) }
        }
        fun find(repaired: Boolean) = texts.firstNotNullOfOrNull { (line, text) ->
            (if (repaired) misreadPin(text) else PIN_LINE.find(text)?.range)?.let { line to it }
        }

        find(repaired = false)?.let { (line, range) ->
            return line.extract(range, line.text.substring(range).filter(Char::isDigit))
        }
        if (!repair) return null

        return find(repaired = true)?.let { (line, range) ->
            line.extract(range, PoValues.poNumber(line.text.substring(range))!!)
                .flag(FieldStatus.REVIEW, UiText(R.string.review_note_char_as_digit))
        }
    }

    /**
     * Where a PIN code stands in which OCR took digits for letters, such as "4OOOO1" or "36400B".
     * A word needs two real digits to count; one is enough when nothing else is on the line.
     */
    private fun misreadPin(text: String): IntRange? = MISREAD_PIN.findAll(text).firstOrNull { found ->
        val digits = found.value.count(Char::isDigit)
        val rest = text.removeRange(found.range)
        val isAlone = rest.replace(PIN_LABEL, "").none(Char::isLetterOrDigit)
        (digits >= 2 && found.value.none(Char::isWhitespace)) || (digits >= 1 && isAlone)
    }?.range

    private fun state(lines: List<Segment>, gstin: Extracted?): Extracted? {

        // A valid GSTIN starts with its state code, which is firmer than the address.
        gstin?.takeIf { it.status != FieldStatus.INVALID }?.let { source ->
            states.firstOrNull { it.second == source.value.take(2) }
                ?.let { return source.copy(value = it.first) }
        }

        return lines.firstNotNullOfOrNull { line ->
            states.firstOrNull { line.text.contains(it.first, ignoreCase = true) }
                ?.let { line.extractAll(it.first) }
        }
    }

    /**
     * The city printed with the PIN code: on the same line ("Kanpur - 208004") or
     * on the line above it. Null when that text is not a plain place name.
     */
    private fun cityOfPin(lines: List<Segment>, repair: Boolean): Extracted? {

        val index = lines.indexOfFirst { PIN_LINE.containsMatchIn(it.text) }.takeIf { it >= 0 }
            ?: lines.indexOfFirst { repair && misreadPin(it.text) != null }
        if (index < 0) return null

        val line = lines[index]
        val pin = PIN_LINE.find(line.text)?.range ?: misreadPin(line.text)!!
        val beforePin = line.text.take(pin.first).replace(PIN_LABEL, "")

        // A line may hold only the state, so the city can be one line further up.
        return sequenceOf(line to beforePin)
            .plus((index - 1 downTo maxOf(0, index - 2)).asSequence().map { lines[it] to lines[it].text })
            // A remaining label ("type : MSE") means the line belongs to something else.
            .filterNot { (_, text) -> ':' in text }
            .firstNotNullOfOrNull { (source, text) -> lastPlace(text)?.let { source to it } }
            ?.let { (source, place) ->
                if (!isPlace(place)) {
                    null
                } else {
                    val start = source.text.lastIndexOf(place)
                    source.extract(start until start + place.length, place.replace(Regex("""\s+"""), " "))
                }
            }
    }

    private fun isPlace(text: String) = PLACE_NAME.matches(text) &&
            !NOT_A_CITY.containsMatchIn(text) && !ORGANISATION.containsMatchIn(text) &&
            // "Pradesh" alone is the end of a state name that was cut off.
            states.none { it.first.endsWith(" $text", ignoreCase = true) && it.first !in CITY_STATES }

    /** The last part of an address line once state and country are removed; null if nothing is left. */
    private fun lastPlace(text: String): String? {

        var parts = text.split(Regex("""[,;:()]|\.\s|\s[-–]|[-–]\s*$"""))
            .map { it.trim(' ', '.', '-', '–').replace(PLACE_PREFIX, "") }
            .filter { part -> part.any(Char::isLetter) }

        fun isState(part: String) = part.equals("India", ignoreCase = true) ||
                states.any { it.first.equals(part, ignoreCase = true) && it.first !in CITY_STATES }

        parts = parts.dropLastWhile(::isState)
        val last = parts.lastOrNull() ?: return null

        // "Jaipur Rajasthan", without a comma
        val state = states.firstOrNull { it.first !in CITY_STATES && last.endsWith(" ${it.first}", ignoreCase = true) }
        return if (state == null) last else last.dropLast(state.first.length).trim()
    }

    private fun city(lines: List<Segment>): Extracted? {

        val names = states.joinToString("|") { Regex.escape(it.first) }
        val beforeStateOrPin = Regex(
            """\b(?!India\b|(?:$names)\b)([A-Z][A-Z ]{2,24}?)\s*[,.\-]+[\s,]*(?:$names|[1-9]\d{5}\b)""", RegexOption.IGNORE_CASE
        )

        val city = beforeStateOrPin.find(lines.joinToString(", ") { it.text })
            ?.groupValues?.get(1)?.trim()?.takeIf(::isPlace) ?: return null

        return lines.firstOrNull { it.text.contains(city) }?.extractAll(city)
    }

    private fun match(lines: List<Segment>, pattern: Regex): Extracted? =
        lines.firstNotNullOfOrNull { line ->
            pattern.find(line.text)?.let { found ->
                val group = found.groups.drop(1).firstOrNull { it != null }
                line.extract(group?.range ?: found.range, (group?.value ?: found.value).trim())
            }
        }

    private fun joined(lines: List<Segment>): Extracted = lines.first().extractAll().copy(
        value = lines.joinToString(", ") { it.text.trim(' ', ',') }.replace(Regex("""\s+,"""), ","),
        box = lines.map { it.box }.reduce(OcrBox::union),
        evidence = lines.joinToString("\n") { it.text }
    ).withConfidence(lines.minOf { it.extractAll().confidence })

    /** Last resort for the buyer: an organisation name at the top of page one. */
    private fun letterhead(): Extracted? = layouts.firstOrNull()?.rows?.take(5)?.flatten()
        ?.firstOrNull { ORGANISATION.containsMatchIn(it.text) && !SUPPLIER.containsMatchIn(it.text) }
        ?.extractAll(factor = 0.7f)

    companion object {
        private const val FIRST_GAP = 5f
        private const val LINE_GAP = 2.2f
        private const val MAX_LINES = 9

        /** In heights of the "From" label. */
        private const val MAX_INDENT = 6f
        private const val STAMP_GAP = 3f

        private const val DETAIL = """(?:\s*(?:Name|Details|Address))*(?:\s*(?:&|and)\s*Address)?\s*(?:[:\-]|$)"""

        private val SUPPLIER = Regex(
            """^(?:To\s*[,.:]?\s*$|To\s*[,.:]?\s*M/s\b\.?|(?:Supplier|Vendor|Seller)$DETAIL|M/s\b\.?)""",
            RegexOption.IGNORE_CASE
        )

        /** Also as OCR misreads it: "Frorn," */
        private val FROM = Regex("""^Fr[o0](?:m|rn)\s*[,.:;]?\s*$""", RegexOption.IGNORE_CASE)
        private val BUYER = Regex(
            """${FROM.pattern}|^(?:(?:Buyer|Purchaser|Bill(?:ed)?\s*To|Invoice\s*To|Issued\s*By)$DETAIL)""",
            RegexOption.IGNORE_CASE
        )
        private val CONSIGNEE = Regex(
            """^(?:Consignee|Ship(?:ped)?\s*To|Deliver(?:y)?\s*(?:To|At|Address))$DETAIL""",
            RegexOption.IGNORE_CASE
        )
        private val CONSIGNEE_COLUMN = Regex("""Consignee\s*""", RegexOption.IGNORE_CASE)
        private val TABLE_SERIAL = Regex("""\d{3}""")
        internal val ANY_PARTY =Regex(
            "${SUPPLIER.pattern}|${BUYER.pattern}|${CONSIGNEE.pattern}", RegexOption.IGNORE_CASE
        )

        /** Text that starts a new part of the document, so it ends an address block. */
        val SECTION_START = Regex(
            """^\(?\s*(?:Other\s+Terms|Terms\b|Description\b|PL\s*No|Item\b|Basic\s+Rate|Total\b|Payment\b|Delivery\s+(?:Terms|Schedule|Date)|This\s+is|With\s+reference|Dear\b|Sub(?:ject)?\s*:|S(?:r|l)?\.?\s*No|Note\b|SVC\b|Warranty|Inspection|Security|P\.?\s?O\.?\s*(?:No|Date)|Tender\b|Digitally)""",
            RegexOption.IGNORE_CASE
        )

        private val NON_ADDRESS = Regex(
            """\b(?:Ph(?:one)?|Tel|Mob(?:ile)?|Contact|E-?mail|Website|Fax|vcode|vendor\s*code|Industry\s*type|GSTIN?|PAN)\b\s*(?:No)?\s*[.:]|@|https?:""",
            RegexOption.IGNORE_CASE
        )
        private val OFFICE = Regex("""^(?:Office\s+of|O/o)\b""", RegexOption.IGNORE_CASE)
        private val ORGANISATION = Regex(
            """\b(?:Railways?|Ltd|Limited|Pvt|LLP|Corporation|Corpn|Company|Industries|Enterprises?|Works|Authority|Board|Department|Ministry|Nigam|Municipal|University|Institute|Hospital)\b""",
            RegexOption.IGNORE_CASE
        )
        private val PIN_LINE = Regex("""\b[1-9]\d{2}\s?\d{3}\b""")
        /** Six characters that are digits or letters OCR confuses with them; case matters ("s" but not "L"). */
        private val MISREAD_PIN =
            Regex("""(?<![A-Za-z0-9|])[1-9Il|SsBZz][0-9OoIl|SsBZz]{2}\s?[0-9OoIl|SsBZz]{3}(?![A-Za-z0-9|])""")
        private val PIN_LABEL = Regex("""\b(?:PIN|Postal)(?:\s*Code)?\s*[:\-.]*\s*$""", RegexOption.IGNORE_CASE)
        private val PLACE_PREFIX = Regex("""^(?:Distt?|District|City)\b\.?\s*""", RegexOption.IGNORE_CASE)
        private val PLACE_NAME = Regex("""[A-Za-z][A-Za-z.\- ]{1,29}""")

        /** These union territories are cities as well, so they are not removed as a state. */
        private val CITY_STATES = setOf("Delhi", "Chandigarh", "Puducherry")

        /** Parts of a street address, which are not the city. */
        private val NOT_A_CITY = Regex(
            """\b(?:Road|Rd|Street|St|Marg|Lane|Chauraha|Chowk|Crossing|Near|Opp|Opposite|Behind|Office|Depot|Stores?|Building|Bhawan|Bhavan|Floor|Block|Sector|Phase|Colony|Estate|Area|Compound|Complex|Plot|Gate|Station|Workshop|Shed|Division|Post|Tehsil|Dy|CMM)\b""",
            RegexOption.IGNORE_CASE
        )
        private val EMAIL = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
        private val PHONE = Regex(
            """\b(?:Ph(?:one)?|Tel|Mob(?:ile)?|Contact)\b[^\d+]{0,12}(\+?\d[\d \-]{7,14}\d)""",
            RegexOption.IGNORE_CASE
        )
    }
}

/** Copy that re-derives the review status; a plain copy() would keep the old one. */
internal fun Extracted.withConfidence(confidence: Float) =
    Extracted(value, confidence, page, box, evidence)
