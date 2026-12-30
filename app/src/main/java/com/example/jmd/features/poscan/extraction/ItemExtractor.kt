package com.example.jmd.features.poscan.extraction

import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.domain.PoItem

/** Reads line items from a column table, or from labelled "Description / Qty / Rate" blocks. */
class ItemExtractor(
    private val layouts: List<PageLayout>,
    private val labels: LabelExtractor
) {

    fun extract(): List<PoItem> = layouts.flatMap(::fromTable).ifEmpty { fromLabels() }

    // ── Column tables ───────────────────────────────────────────

    // Order matters: the first match wins ("Unit Rate" is a rate, not a unit).
    private enum class Column(pattern: String, val isNumeric: Boolean) {
        SERIAL("""^(?:S|Sr|Sl|Item|PO)\.?\s*(?:No|Sr|#)?\.?$|^#$""", true),
        HSN("""HSN|SAC""", true),
        CODE("""\bPL\b|Item\s*Code|(?:Material|Product|Part)\s*(?:Code|No)""", false),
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
            segments.forEach { segment ->
                val cell = cells.firstOrNull { cell ->
                    cell.any { it.box.overlapsHorizontally(segment.box) }
                }
                if (cell != null) cell.add(segment) else cells.add(mutableListOf(segment))
            }

            Header(
                cells = cells.map { cell ->
                    val text = cell.joinToString(" ") { it.text }
                    HeaderCell(
                        Column.entries.firstOrNull { it.regex.containsMatchIn(text) },
                        cell.map { it.box }.reduce(OcrBox::union)
                    )
                }.sortedBy { it.box.left },
                rowCount = count
            ).takeIf { it.isItemTable }
        }
        .maxByOrNull { it.columns.size }

    private fun readBody(layout: PageLayout, header: Header, firstRow: Int): List<PoItem> {

        val items = mutableListOf<MutableMap<Column, MutableList<OcrWord>>>()

        for (row in layout.rows.drop(firstRow)) {

            if (TABLE_END.containsMatchIn(row.joinToString(" ") { it.text })) break

            val cells = mutableMapOf<Column, MutableList<OcrWord>>()
            row.flatMap { it.words }.forEach { word ->
                columnFor(word, header.cells)?.let { cells.getOrPut(it) { mutableListOf() }.add(word) }
            }

            val current = items.lastOrNull()

            // A row without its own numbers is a wrapped description of the item above.
            if (current == null || Column.SERIAL in cells || (cells.hasAmounts() && current.hasAmounts())) {
                items.add(cells)
            } else {
                cells.forEach { (column, words) ->
                    current.getOrPut(column) { mutableListOf() }.addAll(words)
                }
            }
        }

        return items.mapNotNull { toItem(it, layout.number) }
    }

    private fun Map<Column, *>.hasAmounts() =
        Column.QUANTITY in this || Column.RATE in this || Column.AMOUNT in this

    private fun columnFor(word: OcrWord, header: List<HeaderCell>): Column? {

        val index = header.indices.first { i ->
            i == header.lastIndex ||
                    word.box.centerX < (header[i].box.right + header[i + 1].box.left) / 2
        }
        val column = header[index].column

        val figure = word.text.trim('%', '.', ',', ')')
        val isNumber = PoValues.number(figure) != null || PoValues.hasLookalikes(figure)

        return when {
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
            val text = words.joinToString(" ") { it.text }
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
            PoValues.number(PoValues.repairDigits(text))?.let {
                val number = cell.copy(value = PoValues.plain(it))
                if (PoValues.hasLookalikes(text)) {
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

    private fun fromLabels(): List<PoItem> {

        fun all(label: Regex, value: Regex, parse: (String) -> String? = { it }) =
            layouts.flatMap { layout ->
                layout.segments.mapNotNull { labels.at(layout, it, label, value, parse) }
            }

        val descriptions = layouts.flatMap { layout ->
            layout.segments.mapNotNull { description(layout, it) }
        }
        val codes = all(CODE_LABEL, CODE_VALUE)
        val quantities = all(QTY_LABEL, QTY_VALUE)
        val rates = all(RATE_LABEL, MONEY_VALUE, PoValues::repairDigits)
        val hsn = all(HSN_LABEL, HSN_VALUE)

        // With several items, matching by position is only safe when the counts agree.
        fun List<Extracted>.forItem(index: Int): Extracted? =
            if (size == descriptions.size || descriptions.size == 1) getOrNull(index) else null

        fun Extracted.asNumber() = PoValues.number(value)?.let { copy(value = PoValues.plain(it)) }

        return descriptions.mapIndexed { index, description ->

            val quantity = quantities.forItem(index)

            PoItem(
                description = description,
                code = codes.forItem(index),
                hsn = hsn.forItem(index),
                quantity = quantity?.asNumber(),
                unit = quantity?.let(::unitAfter),
                rate = rates.forItem(index)?.asNumber()
            )
        }
    }

    /** The unit printed straight after the quantity ("16 Nos."), if there is one. */
    private fun unitAfter(quantity: Extracted): Extracted? =
        Regex("""${Regex.escape(quantity.value)}\s*([A-Za-z]+)""").find(quantity.evidence)
            ?.let { PoValues.unit(it.groupValues[1]) }
            ?.let { quantity.copy(value = it) }

    private fun description(layout: PageLayout, segment: Segment): Extracted? {

        val label = DESCRIPTION_LABEL.find(segment.text) ?: return null
        val first = segment.text.drop(label.range.last + 1).trim(' ', ':', '-')
        if (first.length < 3) return null

        val lines = mutableListOf(segment)
        while (lines.size < MAX_DESCRIPTION_LINES) {
            val next = layout.below(lines.last(), maxGapInHeights = 1.2f) ?: break
            if (PartyExtractor.SECTION_START.containsMatchIn(next.text)) break
            if (next.box.left - segment.box.left > segment.box.height * 3) break
            lines.add(next)
        }

        return Extracted(
            value = (listOf(first) + lines.drop(1).map { it.text }).joinToString(" "),
            confidence = lines.minOf { it.extractAll().confidence },
            page = layout.number,
            box = lines.map { it.box }.reduce(OcrBox::union),
            evidence = lines.joinToString("\n") { it.text }
        )
    }

    private companion object {
        const val MAX_DESCRIPTION_LINES = 8
        const val MAX_GST = 40.0

        fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

        val TABLE_END = regex(
            """^\s*(?:Sub\s*-?\s*Total|Grand\s*Total|Total|Net\s|Amount\s+(?:in|Chargeable)|Rupees|Terms|Payment|Delivery|Note|Add\b|CGST|SGST|IGST|Freight)"""
        )
        val CURRENCY = regex("""Rs\.?|INR|₹""")
        val DESCRIPTION_LABEL = regex(
            """^(?:Item\s+|Material\s+|Product\s+)?Description(?:\s+of\s+(?:Goods|Items?|Material))?\s*[:\-]"""
        )
        val CODE_LABEL = regex("""\b(?:PL\s*(?:No|Number)|Item\s*Code|(?:Material|Product)\s*Code)\b\.?""")
        val CODE_VALUE = regex("""(?=[A-Z/\-]*\d)[A-Z0-9][A-Z0-9\-/]{3,}""")
        val QTY_LABEL = regex("""\b(?:(?:Item|Order(?:ed)?|Total)\s*)?(?:Qty|Quantity)\b\.?""")
        val QTY_VALUE = regex("""(${PoValues.NUMBER})""")
        val RATE_LABEL = regex("""\b(?:Basic|Unit)\s+(?:Rate|Price)\b|^Rate\b""")
        val MONEY_VALUE = regex(PoValues.MONEY)
        val HSN_LABEL = regex("""\bHSN(?:\s*/\s*SAC)?(?:\s*(?:Code|No))?\b\.?""")
        val HSN_VALUE = regex("""\d{4,8}\b""")
    }
}
