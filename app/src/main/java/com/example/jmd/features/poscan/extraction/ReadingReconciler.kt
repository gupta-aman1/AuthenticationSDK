package com.example.jmd.features.poscan.extraction

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.domain.PoParty
import java.util.Locale

/**
 * Combines several readings of the same PO. A value is only ever one that was
 * actually read, and readings that disagree are shown to the user.
 */
object ReadingReconciler {

    private enum class Kind {
        /** Numbers and codes: one wrong character matters, so any disagreement is reported. */
        EXACT,

        /** Names: punctuation is ignored, and so is a single weaker misreading. */
        NAME,

        /** Long text: rarely identical twice, so the clearest reading is used. */
        PROSE
    }

    private val NAMES = setOf(
        PoField.ORGANISATION, PoField.SIGNER_DESIGNATION, PoField.SIGNED_BY, PoField.PO_TYPE, PoField.ORDER_STATUS
    )
    private val PROSE = setOf(
        PoField.PAYMENT_TERMS, PoField.DELIVERY_TERMS, PoField.INSPECTION_AGENCY,
        PoField.WARRANTY, PoField.SECURITY_DEPOSIT
    )

    private fun kindOf(field: PoField) = when (field) {
        in NAMES -> Kind.NAME
        in PROSE -> Kind.PROSE
        else -> Kind.EXACT
    }

    fun combine(readings: List<PoDocument>): PoDocument {

        if (readings.size == 1) return readings.single()

        return PoDocument(
            fields = PoField.entries.mapNotNull { field ->
                settle(readings.map { it.fields[field] }, kindOf(field))?.let { field to it }
            }.toMap(),
            supplier = party(readings.map { it.supplier }),
            buyer = party(readings.map { it.buyer }),
            consignee = party(readings.map { it.consignee }),
            items = items(readings.map { it.items }),
            printedPageCount = readings.firstNotNullOfOrNull { it.printedPageCount },
            warnings = listOfNotNull(
                UiText(R.string.review_warn_rows)
                    .takeIf { readings.map { it.items.size }.filter { it > 0 }.distinct().size > 1 }
            )
        )
    }

    /** True once every important value was read the same way twice, so another look would add little. */
    fun isSettled(readings: List<PoDocument>): Boolean {

        fun agreed(kind: Kind, value: (PoDocument) -> Extracted?): Boolean {
            val found = readings.mapNotNull(value)
            // A repaired value needs at least one reading that did not have to be repaired.
            return found.size >= 2 && found.distinctBy { key(it, kind) }.size == 1 && found.any { it.note == null }
        }

        val itemCount = readings.map { it.items.size }.distinct().singleOrNull() ?: return false

        return itemCount > 0 && agreed(Kind.NAME) { it.buyer.city } &&
                IMPORTANT.all { field -> agreed(kindOf(field)) { it.fields[field] } } &&
                (0 until itemCount).all { index ->
                    agreed(Kind.EXACT) { it.items[index].quantity } && agreed(Kind.EXACT) { it.items[index].rate }
                }
    }

    private val IMPORTANT = listOf(
        PoField.PO_NUMBER, PoField.PO_DATE, PoField.TOTAL_VALUE, PoField.GST_RATE,
        PoField.ORGANISATION, PoField.SIGNER_DESIGNATION
    )

    private fun party(readings: List<PoParty>): PoParty {

        fun pick(kind: Kind, value: (PoParty) -> Extracted?) = settle(readings.map(value), kind)

        return PoParty(
            name = pick(Kind.NAME) { it.name },
            address = pick(Kind.PROSE) { it.address },
            city = pick(Kind.NAME) { it.city },
            state = pick(Kind.NAME) { it.state },
            pin = pick(Kind.EXACT) { it.pin },
            gstin = pick(Kind.EXACT) { it.gstin },
            phone = pick(Kind.EXACT) { it.phone },
            email = pick(Kind.NAME) { it.email }
        )
    }

    /** Rows are matched by position, which is only safe between readings with the same number of rows. */
    private fun items(readings: List<List<PoItem>>): List<PoItem> {

        val matching = readings.filter { it.isNotEmpty() }.groupBy { it.size }.values
            .maxByOrNull { it.size } ?: return emptyList()

        return matching.first().indices.map { index ->

            fun pick(kind: Kind, value: (PoItem) -> Extracted?) = settle(matching.map { value(it[index]) }, kind)

            PoItem(
                serial = pick(Kind.EXACT) { it.serial },
                description = pick(Kind.PROSE) { it.description },
                code = pick(Kind.EXACT) { it.code },
                hsn = pick(Kind.EXACT) { it.hsn },
                quantity = pick(Kind.EXACT) { it.quantity },
                unit = pick(Kind.NAME) { it.unit },
                rate = pick(Kind.EXACT) { it.rate },
                amount = pick(Kind.EXACT) { it.amount },
                gstRate = pick(Kind.EXACT) { it.gstRate }
            )
        }
    }

    private fun settle(readings: List<Extracted?>, kind: Kind): Extracted? {

        val found = readings.filterNotNull().ifEmpty { return null }

        if (kind == Kind.PROSE) {
            // The clearest reading, unless it lost a good part of the text.
            val longest = found.maxOf { it.value.length }
            return found.filter { it.value.length >= longest * 0.85 }.maxBy { it.confidence }
        }

        val groups = found.groupBy { key(it, kind) }.values

        // Printed twice on the PO, then valid, then read most often, then clearest.
        val winners = groups.maxWith(
            compareBy<List<Extracted>> { group -> group.any { it.isConfirmed } }
                .thenBy { group -> group.any { it.status != FieldStatus.INVALID } }
                .thenBy { it.size }
                .thenBy { group -> group.any { it.status == FieldStatus.OK } }
                .thenBy { group -> group.maxOf { it.confidence } }
        )
        val best = winners.maxWith(
            compareBy<Extracted> { it.isConfirmed }
                .thenBy { it.status == FieldStatus.OK }
                .thenBy { it.confidence }
        )
        if (best.isConfirmed) return best

        val rivals = groups.filter { it !== winners }.filterNot { group ->
            kind == Kind.NAME && winners.size > 1 && group.size == 1 &&
                    group.single().confidence <= best.confidence
        }

        if (rivals.isEmpty()) return best

        val others = rivals.take(2).map { it.first().value }
        return best.flag(
            maxOf(best.status, FieldStatus.REVIEW),
            if (others.size == 1) {
                UiText(R.string.review_note_also_read, others[0])
            } else {
                UiText(R.string.review_note_also_read_two, others[0], others[1])
            }
        )
    }

    private fun key(value: Extracted, kind: Kind): String = value.value.uppercase(Locale.ENGLISH)
        .let { if (kind == Kind.EXACT) it else it.filter(Char::isLetterOrDigit) }
}
