package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.core.states.StateRepository
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import jakarta.inject.Inject

/** Turns OCR pages into a [PoDocument]. Fields that are not on the page stay absent. */
class PoExtractor @Inject constructor(
    private val states: StateRepository,
    private val validator: PoValidator
) {

    fun extract(pages: List<OcrPage>): PoDocument = combine(listOf(read(pages)), pages.size)

    /** Settles several readings of the same pages into one document, then cross-checks it. */
    fun combine(readings: List<PoDocument>, scannedPages: Int): PoDocument =
        validator.validate(ReadingReconciler.combine(readings), scannedPages)

    /** One reading, before any cross-checks. */
    fun read(pages: List<OcrPage>): PoDocument {

        val layouts = pages.map(::PageLayout)
        val labels = LabelExtractor(layouts)
        val parties = PartyExtractor(layouts, states.getStates().map { it.stateName to it.stateCode })

        val buyer = parties.buyer()
        val words = amountsInWords(layouts)

        val fields = buildMap {
            RULES.forEach { rule ->
                if (rule.field !in this) {
                    labels.find(rule.label, rule.value, rule.parse)?.let { put(rule.field, it) }
                }
            }
            gstRate(labels)?.let { put(PoField.GST_RATE, it) }
            putAll(SignatureExtractor(layouts, labels).extract())
            OrganisationExtractor(layouts).find(buyer.name)?.let { put(PoField.ORGANISATION, it) }
            this[PoField.PO_NUMBER]?.let { put(PoField.PO_NUMBER, checkPoNumber(it, this[PoField.TENDER_NUMBER])) }
            this[PoField.TOTAL_VALUE]?.let { put(PoField.TOTAL_VALUE, checkWords(it, words)) }
        }

        return PoDocument(
            fields = fields,
            supplier = parties.supplier(),
            buyer = buyer,
            consignee = parties.consignee(),
            items = ItemExtractor(layouts, labels).extract().map { item ->
                item.copy(
                    code = item.code?.let(::checkCode),
                    rate = item.rate?.let { checkWords(it, words) }
                )
            },
            printedPageCount = printedPageCount(layouts)
        )
    }

    private fun checkPoNumber(number: Extracted, tender: Extracted?) = when {
        // Another reading of the page may still find the digits themselves.
        number.value !in number.evidence ->
            number.flag(FieldStatus.REVIEW, UiText(R.string.review_note_char_as_digit))

        // "No.1 53255358100368": most likely the colon, but it could be the first digit.
        "1 ${number.value}" in number.evidence ->
            number.flag(FieldStatus.REVIEW, UiText(R.string.review_note_char_before))

        number.value == tender?.value ->
            number.flag(FieldStatus.REVIEW, UiText(R.string.review_note_same_as_tender))

        else -> number
    }

    private fun checkCode(code: Extracted) =
        if (PoValues.looksMisread(code.value)) code.flag(FieldStatus.REVIEW, UiText(R.string.review_note_letter_or_digit))
        else code

    /** Line of text to the amount written in words on it, which may wrap onto the next line. */
    private fun amountsInWords(layouts: List<PageLayout>): Map<String, Double> = layouts.flatMap { layout ->
        layout.segments.filter { it.text.contains("Rupees", ignoreCase = true) }.mapNotNull { segment ->
            val below = layout.below(segment)?.text.orEmpty()
            AmountInWords.parse("${segment.text} $below")?.let { segment.text to it }
        }
    }.toMap()

    /** The words are a second printing of the same amount. They confirm or question it, never replace it. */
    private fun checkWords(amount: Extracted, words: Map<String, Double>): Extracted {
        val written = words[amount.evidence] ?: return amount
        val figure = PoValues.number(amount.value) ?: return amount
        return when {
            figure == written -> amount.confirm()
            // The words may leave out the paise, which proves nothing either way.
            figure.toLong() == written.toLong() -> amount
            else -> amount.flag(FieldStatus.REVIEW, UiText(R.string.review_note_amount_in_words, PoValues.plain(written)))
        }
    }

    private fun gstRate(labels: LabelExtractor): Extracted? {

        val percent = regex("""(\d{1,2}(?:\.\d+)?)\s*%""")

        labels.find(regex("""\bI?GST\b(?:\s*Rate)?\s*@?"""), percent)?.let { return it }

        // Intra-state POs may print only the two halves.
        val cgst = labels.find(regex("""\bCGST\b\s*@?"""), percent) ?: return null
        val sgst = labels.find(regex("""\bSGST\b\s*@?"""), percent) ?: return null

        return cgst.copy(value = PoValues.plain(cgst.value.toDouble() + sgst.value.toDouble()))
            .withConfidence(minOf(cgst.confidence, sgst.confidence))
    }

    private fun printedPageCount(layouts: List<PageLayout>): Int? = layouts
        .flatMap { it.segments }
        .firstNotNullOfOrNull { PAGE_OF.find(it.text) }
        ?.groupValues?.get(1)?.toIntOrNull()

    private class Rule(
        val field: PoField,
        label: String,
        value: String,
        val parse: (String) -> String? = { it }
    ) {
        val label = regex(label)
        val value = regex(value)
    }

    private companion object {

        fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

        val PAGE_OF = regex("""^Page\s*\d+\s*(?:/|of)\s*(\d+)""")

        // Also as OCR returns them: "P.0.No.", "P.O.Na.", "P.O.Not"
        const val PO = """(?:\bP[.,]?\s?[O0]\b[.,]?|\bPurchase\s+Order)"""
        const val PO_NO = """\s*(?:N[o0aeg]t?|Number|Num|#)\b[.,]?"""
        const val NO = """\s*(?:No|Number|Num|#)\b\.?"""
        const val CODE = """(?=[A-Z/\-]*\d)[A-Z0-9][A-Z0-9/\-]{2,}"""
        const val TAX_AMOUNT = """(?:\s*@?\s*[\d.]+\s*%)?"""
        const val NOT_PERCENT = """${PoValues.MONEY}(?![\d.]*\s*%)"""

        val amount: (String) -> String? = { text ->
            PoValues.amount(text)?.let(PoValues::plain)
        }

        // New wordings are normally supported by adding a synonym here.
        val RULES = listOf(
            Rule(PoField.PO_NUMBER, """$PO$PO_NO|^Order$NO""", PoValues.PO_NUMBER, PoValues::poNumber),
            Rule(
                PoField.PO_DATE,
                """(?:$PO|^Order)\s*(?:Date|Dt)\b\.?|$PO$PO_NO.{3,40}?\b(?:dated|date|dt)\b\.?""",
                PoValues.DATE, PoValues::date
            ),
            Rule(
                PoField.PO_REFERENCE,
                """\b(?:PO\s+Ref(?:erence)?|Our\s+Ref|Ref(?:erence)?\s*No)\b\.?(?:\s*No\b\.?)?""", CODE
            ),
            Rule(PoField.TENDER_NUMBER, """\bTender$NO""", CODE),
            Rule(PoField.CONTRACT_NUMBER, """\bContract$NO""", CODE),
            Rule(
                PoField.PO_TYPE,
                """\bPurchase\s+Order(?=\s*\()|\bPO\s+Type\b""", """\(?([A-Z][A-Z \-]{2,30})\)?"""
            ),
            Rule(PoField.ORDER_STATUS, """\b(?:Order|PO)\s+Status\b""", """[A-Z][A-Z ]{2,30}"""),
            Rule(
                PoField.DELIVERY_DATE,
                """\bDelivery\s+(?:Date|by|Due)\b|\bDue\s+Date\b|^Complete$""",
                PoValues.DATE, PoValues::date
            ),
            Rule(PoField.TAXABLE_AMOUNT, """\bTaxable\s+(?:Amount|Value)\b""", PoValues.MONEY, amount),
            Rule(PoField.DISCOUNT, """^Discount\b""", NOT_PERCENT, amount),
            Rule(PoField.CGST, """^CGST\b$TAX_AMOUNT""", NOT_PERCENT, amount),
            Rule(PoField.SGST, """^SGST\b$TAX_AMOUNT""", NOT_PERCENT, amount),
            Rule(PoField.IGST, """^IGST\b$TAX_AMOUNT""", NOT_PERCENT, amount),
            Rule(PoField.FREIGHT, """^Freight(?:\s+Charges)?\b""", PoValues.MONEY, amount),
            Rule(PoField.OTHER_CHARGES, """^Other\s+Charges\b""", PoValues.MONEY, amount),
            Rule(
                PoField.TOTAL_VALUE,
                """\bTotal\s+(?:Order|PO|Purchase\s+Order|Contract)\s+(?:Value|Amount)\b|\bGrand\s+Total\b""",
                PoValues.MONEY, amount
            ),
            Rule(
                PoField.TOTAL_VALUE,
                """\bNet\s+(?:Amount|Payable|Total)\b|\bTotal\s+(?:Amount|Value)\b""",
                PoValues.MONEY, amount
            ),
            Rule(PoField.PAYMENT_TERMS, """\bPayment\s+Terms?\b""", """[A-Z0-9].{2,200}"""),
            Rule(PoField.DELIVERY_TERMS, """\bDelivery\s+Terms?\b""", """[A-Z0-9].{2,200}"""),
            Rule(PoField.DELIVERY_TERMS, """^\d?\s*(?=FOR\s+Destination)""", """FOR\s+Destination"""),
            Rule(
                PoField.INSPECTION_AGENCY,
                """\bInspection\s+(?:Agency|Authority|by)\b""", """[A-Z][A-Z .,/&\-]{1,60}"""
            ),
            Rule(PoField.WARRANTY, """\bWarranty(?:\s+Period)?\b""", """([A-Z0-9][^)]{2,120})"""),
            Rule(PoField.SECURITY_DEPOSIT, """\bSecurity\s+(?:Deposit|Money)\b""", """[A-Z0-9₹].{0,80}""")
        )
    }
}
