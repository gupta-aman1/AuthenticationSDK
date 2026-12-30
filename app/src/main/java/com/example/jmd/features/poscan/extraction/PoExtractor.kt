package com.example.jmd.features.poscan.extraction

import com.example.core.states.StateRepository
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import jakarta.inject.Inject

/** Turns OCR pages into a [PoDocument]. Fields that are not on the page stay absent. */
class PoExtractor @Inject constructor(
    private val states: StateRepository,
    private val validator: PoValidator
) {

    fun extract(pages: List<OcrPage>): PoDocument {

        val layouts = pages.map(::PageLayout)
        val labels = LabelExtractor(layouts)
        val parties = PartyExtractor(layouts, states.getStates().map { it.stateName to it.stateCode })

        val fields = buildMap {
            RULES.forEach { rule ->
                if (rule.field !in this) {
                    labels.find(rule.label, rule.value, rule.parse)?.let { put(rule.field, it) }
                }
            }
            gstRate(labels)?.let { put(PoField.GST_RATE, it) }
            putAll(signature(layouts, labels))
        }

        return validator.validate(
            document = PoDocument(
                fields = fields,
                supplier = parties.supplier(),
                buyer = parties.buyer(),
                consignee = parties.consignee(),
                items = ItemExtractor(layouts, labels).extract()
            ),
            scannedPages = pages.size,
            printedPageCount = printedPageCount(layouts)
        )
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

    /** Printed signature text only. It does not prove the signature is cryptographically valid. */
    private fun signature(
        layouts: List<PageLayout>,
        labels: LabelExtractor
    ): Map<PoField, Extracted> {

        val signed = regex("""Digitally\s+signed\s+by\b""")
        val end = regex("""^(?:Date|Reason|Location|for\b|\d)""")

        val best = layouts.flatMap { layout ->
            layout.segments.mapNotNull { segment ->

                val label = signed.find(segment.text) ?: return@mapNotNull null

                val following = generateSequence(layout.below(segment, 1.5f)) { layout.below(it, 1.5f) }
                    .take(3)
                    .takeWhile { !end.containsMatchIn(it.text) }
                    .toList()

                val first = segment.text.drop(label.range.last + 1).trim(' ', ':')
                val name = (listOf(first) + following.map { it.text })
                    .filter { it.isNotBlank() }
                    .joinToString(" ")

                val used = listOf(segment) + following

                name.takeIf { it.isNotBlank() }?.let {
                    segment.extractAll(it)
                        .copy(evidence = used.joinToString("\n") { line -> line.text })
                        .withConfidence(used.minOf { line -> line.extractAll().confidence })
                }
            }
        }
            // "Name, Designation" is the fuller form when the signature is printed twice.
            .maxByOrNull { (if (',' in it.value) 1f else 0f) + it.confidence }

        return buildMap {
            best?.let {
                put(PoField.SIGNED_BY, it.copy(value = it.value.substringBefore(',').trim()))
                it.value.substringAfter(',', "").trim().takeIf(String::isNotBlank)?.let { role ->
                    put(PoField.SIGNER_DESIGNATION, it.copy(value = role))
                }
            }
            labels.find(regex("""^Date\b"""), regex("""\d{4}\.\d{2}\.\d{2}"""), PoValues::date)
                ?.let { put(PoField.SIGNATURE_DATE, it) }
        }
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

        const val PO = """(?:\bP\.?\s?O\b\.?|\bPurchase\s+Order)"""
        const val NO = """\s*(?:No|Number|Num|#)\b\.?"""
        const val CODE = """(?=[A-Z/\-]*\d)[A-Z0-9][A-Z0-9/\-]{2,}"""
        const val TAX_AMOUNT = """(?:\s*@?\s*[\d.]+\s*%)?"""
        const val NOT_PERCENT = """${PoValues.MONEY}(?![\d.]*\s*%)"""

        val amount: (String) -> String? = { text ->
            PoValues.number(PoValues.repairDigits(text))?.let(PoValues::plain)
        }

        // New wordings are normally supported by adding a synonym here.
        val RULES = listOf(
            Rule(PoField.PO_NUMBER, """$PO$NO|^Order$NO""", CODE),
            Rule(
                PoField.PO_DATE,
                """(?:$PO|^Order)\s*(?:Date|Dt)\b\.?|$PO$NO.{3,40}?\b(?:dated|date|dt)\b\.?""",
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
