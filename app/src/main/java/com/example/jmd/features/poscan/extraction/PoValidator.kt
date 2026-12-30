package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.domain.SellerIdentity
import jakarta.inject.Inject
import java.util.Locale
import kotlin.math.abs

/** Cross-checks the extracted values. It flags disagreements and never changes a value. */
class PoValidator @Inject constructor() {

    fun validate(document: PoDocument, scannedPages: Int): PoDocument {

        val warnings = document.warnings.toMutableList()
        val printedPageCount = document.printedPageCount

        if (printedPageCount != null && printedPageCount > scannedPages) {
            warnings += UiText(R.string.review_warn_missing_pages, printedPageCount, scannedPages)
        }

        document.supplier.name?.let { supplier ->
            if (!SellerIdentity.matches(supplier.value, document.supplier.gstin?.value)) {
                warnings += UiText(R.string.review_warn_other_supplier, supplier.value, SellerIdentity.NAME)
            }
        }

        val items = document.items.map(::checkAmount)
        if (items.isEmpty()) warnings += UiText(R.string.review_warn_no_items)

        val total = document.fields[PoField.TOTAL_VALUE]
        val calculated = calculatedTotal(document, items)
        val stated = total?.number()

        val fields = if (calculated != null && stated != null && calculated.none { close(it, stated) }) {
            warnings += UiText(R.string.review_warn_total, rupees(calculated.last()), rupees(stated))
            document.fields +
                    (PoField.TOTAL_VALUE to total.flag(FieldStatus.REVIEW, UiText(R.string.review_note_total)))
        } else {
            document.fields
        }

        return document.copy(items = items, fields = fields, warnings = warnings)
    }

    private fun checkAmount(item: PoItem): PoItem {

        val expected = lineAmount(item) ?: return item
        val stated = item.amount?.number() ?: return item

        // The amount column may or may not include tax.
        val gst = item.gstRate?.number() ?: 0.0
        if (close(stated, expected) || close(stated, expected * (1 + gst / 100))) return item

        val note = UiText(R.string.review_note_amount)
        return item.copy(
            quantity = item.quantity?.flag(FieldStatus.REVIEW, note),
            rate = item.rate?.flag(FieldStatus.REVIEW, note),
            amount = item.amount.flag(FieldStatus.REVIEW, note)
        )
    }

    /**
     * Totals the PO could legitimately be stating (with or without tax and
     * charges), ending with the full one. Null when an item is incomplete.
     */
    private fun calculatedTotal(document: PoDocument, items: List<PoItem>): List<Double>? {

        val amounts = items.map { lineAmount(it) ?: return null }.ifEmpty { return null }

        fun field(key: PoField) = document.fields[key]?.number() ?: 0.0

        val discount = field(PoField.DISCOUNT)
        val documentRate = field(PoField.GST_RATE)
        val charges = field(PoField.FREIGHT) + field(PoField.OTHER_CHARGES)

        val basic = amounts.sum() - discount
        val tax = items.zip(amounts).sumOf { (item, amount) ->
            amount * (item.gstRate?.number() ?: documentRate) / 100
        } - discount * documentRate / 100

        return listOf(basic, basic + charges, basic + tax, basic + tax + charges)
    }

    private fun lineAmount(item: PoItem): Double? {
        val quantity = item.quantity?.number() ?: return null
        val rate = item.rate?.number() ?: return null
        return quantity * rate
    }

    private fun rupees(amount: Double) = String.format(Locale.ENGLISH, "%.2f", amount)

    private fun Extracted.number(): Double? = PoValues.number(value)

    /** Allows for rounding to the rupee. */
    private fun close(a: Double, b: Double) = abs(a - b) <= maxOf(1.0, abs(b) * 0.0005)
}
