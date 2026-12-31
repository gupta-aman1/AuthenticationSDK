package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.domain.PoItem
import kotlin.math.abs

/** Reads line items from a column table, or from labelled "Description / Qty / Rate" blocks. */
class ItemExtractor(
    private val layouts: List<PageLayout>,
    private val labels: LabelExtractor
) {

    fun extract(): List<PoItem> = layouts.flatMap(::fromTable).ifEmpty { fromLabels() }

    // ── Column tables ───────────────────────────────────────────

    // Order matters: the first match wins ("Unit Rate" is a rate, not a unit).
    private enum class Column(pattern: String, val isNumeric: Boolean) {
        SERIAL("""^(?:S|Sr|Sl|Item|PO)\.?\s*(?:No|Sr|N|#)?\.?$|^#$""", true),
        HSN("""HSN|SAC""", true),
        CODE("""\bPL\b|Item\s*Code|(?:Material|Product|Part)\s*(?:Code|No)""", false),
        TAX_AMOUNT("""\b(?:[CSI]?GST|Tax)\b.*(?:Amount|Amt|Value)""", true),
        GST("""GST|Tax\s*%|Tax\s*Rate""", true),
        DESCRIPTION("""Description|Particulars|Item\s*Name|\bGoods\b|\bMaterial\b|\bProduct\b""", false),
        QUANTITY("""Qty|Quantity""", true),
        DISCOUNT("""Disc""", true),
        RATE("""\bRate\b|\bPrice\b""", true),
        UNIT("""^UOM$|^Units?$|^Per$""", false),
        AMOUNT("""Amount|Amt|Value|Total""", true);

        val regex = Regex(pattern, RegexOption.IGNORE_CASE)
    }

    private class HeaderCell(val column: Column?, val box: OcrBox)

    private class Header(val cells: List<HeaderCell>, val rowCount: Int) {
        val columns = cells.mapNotNull { it.column }.toSet()

        val isItemTable
            get() = Column.DESCRIPTION in columns && Column.QUANTITY in columns &&
                    (Column.RATE in columns || Column.AMOUNT in columns)
    }

    private fun fromTable(layout: PageLayout): List<PoItem> = layout.rows.indices
        .firstNotNullOfOrNull { start ->
            readHeader(layout, start)
                ?.let { readBody(layout, it, start + it.rowCount) }
                ?.takeIf { it.isNotEmpty() }
        }.orEmpty()

    /** Headers may wrap ("Ordered" above "Qty."), so up to three rows are merged by column. */
    private fun readHeader(layout: PageLayout, start: Int): Header? = (1..3)
        .mapNotNull { count ->

            val segments = layout.rows.drop(start).take(count).flatten()
            if (segments.any { it.text.any(Char::isDigit) }) return@mapNotNull null

            val cells = mutableListOf<MutableList<Segment>>()
            segments.flatMap(::splitHeadings).forEach { segment ->
                val cell = cells.firstOrNull { cell ->
                    cell.any { it.box.overlapsHorizontally(segment.box) }
                }
                if (cell != null) cell.add(segment) else cells.add(mutableListOf(segment))
            }

            Header(
                cells = cells.sortedBy { cell -> cell.minOf { it.box.left } }.let { sorted ->
                    val texts = sorted.map { cell -> cell.joinToString(" ") { it.text } }
                    val columns = columnsOf(texts)
                    sorted.mapIndexed { i, cell ->
                        HeaderCell(columns[i], cell.map { it.box }.reduce(OcrBox::union))
                    }
                },
                rowCount = count
            ).takeIf { it.isItemTable }
        }
        .maxByOrNull { it.columns.size }

    /** Narrow columns can be read as one heading: "S.N. Particulars". */
    private fun splitHeadings(segment: Segment): List<Segment> {

        val split = (1 until segment.words.size).firstOrNull { i ->
            val before = segment.words.take(i)
            val after = segment.words.drop(i)
            val left = columnNamed(before.joinToString(" ") { it.text })
            val right = columnNamed(after.joinToString(" ") { it.text })
            left != null && right != null && left != right &&
                    after.first().box.left - before.last().box.right > segment.box.height * HEADING_GAP
        } ?: return listOf(segment)

        return listOf(Segment(segment.words.take(split), segment.page)) +
                splitHeadings(Segment(segment.words.drop(split), segment.page))
    }

    private fun columnNamed(heading: String) = Column.entries.firstOrNull { it.regex.containsMatchIn(heading) }

    /** A table can show an amount before and after tax. Only the one before tax is the item's own amount. */
    private fun columnsOf(headings: List<String>): List<Column?> {

        val columns = headings.map(::columnNamed)
        val amounts = columns.indices.filter { columns[it] == Column.AMOUNT }
        val basic = amounts.firstOrNull { !WITH_TAX.containsMatchIn(headings[it]) } ?: amounts.firstOrNull()

        return columns.mapIndexed { i, column -> column.takeIf { it != Column.AMOUNT || i == basic } }
    }

    private fun readBody(layout: PageLayout, header: Header, firstRow: Int): List<PoItem> {

        val rows = mutableListOf<BodyRow>()

        for (row in layout.linkedRows(layout.rows.drop(firstRow).flatten())) {

            if (TABLE_END.containsMatchIn(row.joinToString(" ") { it.text })) break

            val cells = mutableMapOf<Column, MutableList<OcrWord>>()
            row.filterNot { isHeading(it, header.cells) }.flatMap { it.words }.forEach { word ->
                columnFor(word, header.cells)?.let { cells.getOrPut(it) { mutableListOf() }.add(word) }
            }
            rows.add(BodyRow(cells, row.first().box.centerY))
        }

        return itemsOf(rows).mapNotNull { toItem(it, layout.number) }
    }

    private class BodyRow(val cells: Map<Column, List<OcrWord>>, val y: Float)

    private fun itemsOf(rows: List<BodyRow>): List<Map<Column, List<OcrWord>>> {

        val figures = rows.filter { it.cells.hasAmounts() }
        if (figures.isEmpty()) return emptyList()

        val groups = mutableListOf<MutableList<BodyRow>>()

        if (rows.first() !in figures && Column.SERIAL !in rows.first().cells) {
            // The figures are centred beside a longer description, so its lines belong to the nearest figures.
            rows.groupByTo(linkedMapOf()) { row -> figures.minBy { abs(it.y - row.y) } }.values.mapTo(groups) { it.toMutableList() }
        } else {
            for (row in rows) {
                val current = groups.lastOrNull()
                // A second quantity, rate or amount cannot belong to the same item; other rows continue it.
                val startsItem = current == null || Column.SERIAL in row.cells ||
                        FIGURES.any { column -> column in row.cells && current.any { column in it.cells } }
                if (startsItem) groups.add(mutableListOf(row)) else current.add(row)
            }
        }

        return groups.map { group ->
            group.flatMap { it.cells.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.flatten() }
        }
    }

    private fun Map<Column, *>.hasAmounts() = FIGURES.any { it in this }

    private fun columnAt(box: OcrBox, header: List<HeaderCell>): Column? = header.indices
        .first { i -> i == header.lastIndex || box.centerX < (header[i].box.right + header[i + 1].box.left) / 2 }
        .let { header[it].column }

    /** On curved paper the last line of a wrapped heading can end up below the first item. */
    private fun isHeading(segment: Segment, header: List<HeaderCell>) = segment.text.none(Char::isDigit) &&
            segment.words.size <= 2 && columnNamed(segment.text) != null &&
            columnAt(segment.box, header) != Column.DESCRIPTION

    private fun columnFor(word: OcrWord, header: List<HeaderCell>): Column? {

        val column = columnAt(word.box, header)

        val figure = word.text.trim('%', '.', ',', ')')
        val isNumber = figure.any(Char::isDigit) && PoValues.amount(figure) != null

        return when {
            // "8.8 with nut" starting a wrapped line is not a serial number.
            column == Column.SERIAL && !SERIAL_NUMBER.matches(word.text) && word.text.any(Char::isLetterOrDigit) -> Column.DESCRIPTION
            column == null || !column.isNumeric || isNumber -> column
            word.text.none(Char::isLetterOrDigit) || CURRENCY.matches(word.text) -> null
            // "16 Nos." printed inside the quantity column
            column == Column.QUANTITY && PoValues.unit(word.text) != null -> Column.UNIT
            // Other text in a number column is description overflowing its header.
            else -> Column.DESCRIPTION
        }
    }

    private fun toItem(cells: Map<Column, List<OcrWord>>, page: Int): PoItem? {

        fun cell(column: Column): Extracted? = cells[column]?.let { words ->
            // Table lines are sometimes read as "|". In a figure that could also be a 1, so it is kept there.
            val text = words.joinToString(" ") { it.text }
                .let { if (column.isNumeric) it else it.replace("|", " ").replace(SPACES, " ").trim() }
            if (text.isEmpty()) return@let null
            Extracted(
                value = text,
                confidence = words.minOf { it.confidence },
                page = page,
                box = words.map { it.box }.reduce(OcrBox::union),
                evidence = text
            )
        }

        fun number(column: Column): Extracted? = cell(column)?.let { cell ->
            val text = cell.value.removeSuffix("%")
            PoValues.amount(text)?.let {
                val number = cell.copy(value = PoValues.plain(it))
                if (PoValues.isUnclear(text)) {
                    number.flag(FieldStatus.REVIEW, LabelExtractor.UNCLEAR_FIGURE)
                } else {
                    number
                }
            }
        }

        val item = PoItem(
            serial = cell(Column.SERIAL),
            description = cell(Column.DESCRIPTION) ?: return null,
            code = cell(Column.CODE),
            hsn = cell(Column.HSN),
            quantity = number(Column.QUANTITY),
            unit = cell(Column.UNIT)?.let { cell ->
                PoValues.unit(cell.value)?.let { cell.copy(value = it) }
            },
            rate = number(Column.RATE),
            amount = number(Column.AMOUNT),
            gstRate = number(Column.GST)?.takeIf { it.value.toDouble() <= MAX_GST }
        )

        return item.takeIf { it.quantity != null || it.rate != null || it.amount != null }
    }

    // ── Labelled blocks ─────────────────────────────────────────

    /** @property isDoubtful a quantity from the text of a description, such as "TOTAL QUANTITY = 94 NOS" for a set */
    private class Part(val column: Column, val row: Int, val value: Extracted, val isDoubtful: Boolean = false)

    /**
     * An item is kept when any of its main parts was read, so that one misread
     * label costs one field and not the whole item.
     */
    private fun fromLabels(): List<PoItem> {

        // The PO then prints every item's quantity under this label, so a total in a description is never one.
        val hasItemQuantity = layouts.any { layout -> layout.segments.any { ITEM_QTY_LABEL.containsMatchIn(it.text) } }

        val parts = layouts.flatMapIndexed { page, layout ->
            val descriptions = layout.segments.flatMap { descriptionLines(layout, it) }.toSet()
            layout.rows.flatMapIndexed { index, row ->
                row.flatMap { segment -> partsIn(layout, segment, page * ROWS_PER_PAGE + index, segment in descriptions) }
            }
        }.filterNot { it.isDoubtful && hasItemQuantity }

        // Without its colon, "Description" only counts beside other labelled values.
        val hasOthers = parts.any { it.column != Column.DESCRIPTION }
        val certain = parts.filter { it.column != Column.DESCRIPTION || hasOthers || DESCRIPTION_COLON.containsMatchIn(it.value.evidence) }

        return blocks(certain)
            .filter { block -> Column.DESCRIPTION in block || (Column.CODE in block && block.keys.any { it in FIGURES }) }
            .map { block ->
                val quantity = block[Column.QUANTITY]
                PoItem(
                    description = block[Column.DESCRIPTION],
                    code = block[Column.CODE],
                    hsn = block[Column.HSN],
                    quantity = quantity?.asNumber(),
                    unit = quantity?.let(::unitAfter),
                    rate = block[Column.RATE]?.asNumber()
                )
            }
    }

    /** A "1" read as a letter ("l Nos.") is repaired, but the user must confirm it. */
    private fun Extracted.asNumber(): Extracted? =
        PoValues.number(value)?.let { copy(value = PoValues.plain(it)) }
            ?: PoValues.amount(value)?.let {
                copy(value = PoValues.plain(it)).flag(FieldStatus.REVIEW, LabelExtractor.UNCLEAR_FIGURE)
            }

    private fun partsIn(layout: PageLayout, segment: Segment, row: Int, isDescription: Boolean): List<Part> {

        fun part(column: Column, label: Regex, value: Regex, parse: (String) -> String? = { it }) =
            labels.at(layout, segment, label, value, parse)?.let { Part(column, row, it) }

        return listOfNotNull(
            part(Column.CODE, PL_LABEL, PL_VALUE)?.let { Part(it.column, row, plNumber(it.value)) }
                ?: part(Column.CODE, CODE_LABEL, CODE_VALUE),
            part(Column.QUANTITY, QTY_LABEL, QTY_VALUE)?.let {
                // Without its "=", a wrapped "TOTAL QUANTITY 94 NOS" looks like a label.
                if (!isDescription) Part(it.column, row, it.value, isDoubtful = TOTAL_QTY.containsMatchIn(segment.text))
                else Part(it.column, row, it.value.flag(FieldStatus.REVIEW, LabelExtractor.UNCLEAR_FIGURE), isDoubtful = true)
            },
            description(layout, segment)?.let { Part(Column.DESCRIPTION, row, it) },
            part(Column.HSN, HSN_LABEL, HSN_VALUE),
            part(Column.RATE, RATE_LABEL, MONEY_VALUE) { PoValues.amount(it)?.let(PoValues::plain) }
        )
    }

    /** Railway PL numbers have digits only, so "33210124O042" has a misread digit. */
    private fun plNumber(code: Extracted): Extracted {
        val hasGap = code.value.any(Char::isWhitespace)
        val digits = code.value.takeIf { hasGap || PoValues.looksMisread(it) }?.let(PoValues::poNumber) ?: return code
        if (hasGap) return code.copy(value = digits).flag(FieldStatus.REVIEW, UiText(R.string.review_note_two_parts))
        return code.copy(value = digits).flag(FieldStatus.REVIEW, UiText(R.string.review_note_char_as_digit))
    }

    /** Groups the parts of each item. The first value of a kind is used, as a delivery schedule may repeat it. */
    private fun blocks(parts: List<Part>): List<Map<Column, Extracted>> =
        partBlocks(parts).map { block -> block.mapValues { it.value.value } }

    private fun partBlocks(parts: List<Part>): List<Map<Column, Part>> {

        val first = firstInBlock(parts)
        val blocks = mutableListOf<MutableMap<Column, Part>>()

        for (part in parts) {
            val current = blocks.lastOrNull()
            val startsItem = current == null || when (part.column) {
                first -> Column.CODE in current || Column.DESCRIPTION in current
                Column.CODE, Column.DESCRIPTION -> part.column in current
                else -> false
            }
            when {
                startsItem -> blocks.add(mutableMapOf(part.column to part))
                current[part.column]?.isDoubtful != false -> current[part.column] = part
            }
        }

        return blocks
    }

    /** Whether items begin with their code or their description: the two are closest within one item. */
    private fun firstInBlock(parts: List<Part>): Column {

        fun gap(from: Column, to: Column) = parts.filter { it.column == from }
            .mapNotNull { start -> parts.firstOrNull { it.column == to && it.row >= start.row }?.let { it.row - start.row } }
            .ifEmpty { null }?.average() ?: Double.MAX_VALUE

        return if (gap(Column.DESCRIPTION, Column.CODE) < gap(Column.CODE, Column.DESCRIPTION)) Column.DESCRIPTION else Column.CODE
    }

    /** The unit printed straight after the quantity ("16 Nos."), if there is one. */
    private fun unitAfter(quantity: Extracted): Extracted? =
        Regex("""${Regex.escape(quantity.value)}\s*([A-Za-z]+)""").findAll(quantity.evidence)
            // A "1" read as "l" also occurs in "ltem".
            .firstNotNullOfOrNull { PoValues.unit(it.groupValues[1]) }
            ?.let { quantity.copy(value = it) }

    private fun description(layout: PageLayout, segment: Segment): Extracted? {

        val lines = descriptionLines(layout, segment).ifEmpty { return null }

        return Extracted(
            value = (listOf(afterDescriptionLabel(segment)) + lines.drop(1).map { it.text }).joinToString(" "),
            confidence = lines.minOf { it.extractAll().confidence },
            page = layout.number,
            box = lines.map { it.box }.reduce(OcrBox::union),
            evidence = lines.joinToString("\n") { it.text }
        )
    }

    private fun afterDescriptionLabel(segment: Segment): String? = DESCRIPTION_LABEL.find(segment.text)
        ?.let { segment.text.drop(it.range.last + 1).trim(' ', ':', '-') }

    /** The labelled line and the lines it continues on; empty when [segment] does not start a description. */
    private fun descriptionLines(layout: PageLayout, segment: Segment): List<Segment> {

        val first = afterDescriptionLabel(segment) ?: return emptyList()
        if (first.length < 3 || TABLE_HEADING.containsMatchIn(first)) return emptyList()

        val lines = mutableListOf(segment)
        while (lines.size < MAX_DESCRIPTION_LINES) {
            val next = layout.below(lines.last(), maxGapInHeights = 1.2f) ?: break
            val isLabel = PartyExtractor.SECTION_START.containsMatchIn(next.text) || startsWithLabel(next.text)
            if (isLabel && !DESCRIBED_TOTAL.containsMatchIn(next.text)) break
            if (next.box.left - segment.box.left > segment.box.height * 3) break
            lines.add(next)
        }

        return lines
    }

    private fun startsWithLabel(text: String) = listOf(PL_LABEL, CODE_LABEL, QTY_LABEL, RATE_LABEL, HSN_LABEL)
        .any { it.find(text)?.range?.first == 0 }

    private companion object {
        const val MAX_DESCRIPTION_LINES = 8
        const val MAX_GST = 40.0
        const val CODE_PATTERN = """(?=[A-Z/\-]*\d)[A-Z0-9][A-Z0-9\-/]{3,}"""
        const val HEADING_GAP = 0.6f
        const val ROWS_PER_PAGE = 10_000

        val FIGURES = listOf(Column.QUANTITY, Column.RATE, Column.AMOUNT)
        val SERIAL_NUMBER = Regex("""\d{1,3}[.)]?""")

        fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

        val TABLE_END = regex(
            """^\s*(?:Sub\s*-?\s*Total|Grand\s*Total|Total|Net\s|Amount\s+(?:in|Chargeable)|Rupees|Terms|Payment|Delivery|Note|Add\b|CGST|SGST|IGST|Freight)"""
        )
        val CURRENCY = regex("""Rs\.?|INR|₹""")
        val DESCRIPTION_LABEL = regex(
            """^(?:Item\s+|Material\s+|Product\s+)?Description(?:\s+of\s+(?:Goods|Items?|Material))?\b\s*[:\-]?"""
        )
        val DESCRIPTION_COLON = regex("""^[^:\-]{0,40}Description[^:\-]{0,20}[:\-]""")
        val TABLE_HEADING = regex("""^(?:Qty|Quantity|Units?|UOM|HSN|Rate|Price|Amount|Value)\b""")
        val WITH_TAX = regex("""Total|Net\b|Gross|Incl""")
        val SPACES = Regex("""\s+""")
        /** Up to 12 digits, which OCR may split at a wide gap. */
        val PL_VALUE = regex("""(?=[\dA-Z ]{4,13}$)\d[\dA-Z]{1,10}\s\d{1,9}$|${CODE_PATTERN}""")
        val PL_LABEL = regex("""\bPL\s*(?:No|Number)\b\.?""")
        val CODE_LABEL = regex("""\b(?:PL\s*(?:No|Number)|Item\s*Code|(?:Material|Product)\s*Code)\b\.?""")
        val CODE_VALUE = regex(CODE_PATTERN)
        val QTY_LABEL = regex("""\b(?:(?:Item|Order(?:ed)?|Total)\s*)?(?:Qty|Quantity)\b\.?""")
        /** Also as OCR misreads it: "ltem Qty" */
        val ITEM_QTY_LABEL = regex("""(?:^|\s)[Il1|]te(?:m|rn)\s*(?:Qty|Quantity)\b""")
        val TOTAL_QTY = regex("""^Total\s*(?:Qty|Quantity)\b""")
        /** "QUANTITY = 94 NOS" is a sentence of the description; labels are followed by a colon. */
        val DESCRIBED_TOTAL = regex("""^(?:Total\s*)?(?:Qty|Quantity)\b\.?\s*=""")
        val QTY_VALUE = regex("""(${PoValues.NUMBER}|[lI|][\dlI|]*(?=\s*(?:Nos?|Sets?|Each|Pcs|Pairs?|Kgs?|Mtrs?|Ltrs?|Lot|Job)\b))""")
        val RATE_LABEL = regex("""\b(?:Basic|Unit)\s+(?:Rate|Price)\b|^Rate\b""")
        val MONEY_VALUE = regex(PoValues.MONEY)
        val HSN_LABEL = regex("""\bHSN(?:\s*/\s*SAC)?(?:\s*(?:Code|No))?\b\.?""")
        val HSN_VALUE = regex("""\d{4,8}\b""")
    }
}
