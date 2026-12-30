package com.example.jmd.features.poscan.presentation

import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.domain.PoParty
import java.util.Locale

/** An editable value that remembers what was read from the PO. */
data class ReviewField(
    val value: String = "",
    val source: Extracted? = null,
    /** Shown while the field is empty, for values the user must then enter. */
    val missingNote: String? = null
) {

    val isEdited get() = value != source?.value.orEmpty()

    val needsReview
        get() = if (source == null) missingNote != null && value.isBlank()
        else !isEdited && source.status != FieldStatus.OK

    fun edit(value: String) = copy(value = value)

    companion object {
        fun of(source: Extracted?, missingNote: String? = null) =
            ReviewField(source?.value.orEmpty(), source, missingNote)
    }
}

data class ReviewParty(
    val name: ReviewField = ReviewField(),
    val phone: ReviewField = ReviewField(),
    val address: ReviewField = ReviewField(),
    val gstin: ReviewField = ReviewField(),
    /** Only used to find the state; the invoice has no field for it. */
    val pin: ReviewField = ReviewField(),
    val state: StateModel? = null,
    /** False for a state printed on the PO, saved with a customer or chosen by the user. */
    val isStateFromPin: Boolean = false,
    /** Where the state came from, or why it must be selected by hand. */
    val stateNote: String? = null
) {
    val needsReview get() = listOf(name, phone, address, gstin, pin).any { it.needsReview }
}

data class ReviewItem(
    val id: Int,
    val description: ReviewField = ReviewField(),
    val hsn: ReviewField = ReviewField(),
    val quantity: ReviewField = ReviewField(),
    val unit: ReviewField = ReviewField(),
    val rate: ReviewField = ReviewField(),
    /** Shown for checking only; the invoice has no field for these. */
    val code: String? = null,
    val printedAmount: String? = null
) {
    val isComplete
        get() = description.value.isNotBlank() &&
                (quantity.value.toDoubleOrNull() ?: 0.0) > 0 &&
                (rate.value.toDoubleOrNull() ?: 0.0) > 0

    val needsReview get() = listOf(description, hsn, quantity, unit, rate).any { it.needsReview }
}

data class PoReview(
    val poNumber: ReviewField = ReviewField(),
    val poDate: ReviewField = ReviewField(),
    val buyer: ReviewParty = ReviewParty(),
    val consignee: ReviewParty = ReviewParty(),
    val items: List<ReviewItem> = emptyList(),
    val taxRate: Int? = null,
    val otherFields: Map<PoField, Extracted> = emptyMap(),
    val warnings: List<String> = emptyList(),
    val customerMatches: List<CustomerSuggestion> = emptyList(),
    val existingInvoices: List<String> = emptyList()
) {
    val fieldsToCheck: Int
        get() = listOf(poNumber, poDate).count { it.needsReview } +
                listOf(buyer, consignee).count { it.needsReview } +
                items.count { it.needsReview }

    /** What must be fixed before the invoice form can be filled; null when ready. */
    val blockingProblem: String?
        get() = when {
            buyer.name.value.isBlank() -> "Please enter the buyer name."
            // A blank state would be saved as an inter-state (IGST) bill.
            buyer.state == null -> "Please select the buyer's state. It decides CGST/SGST or IGST."
            items.isEmpty() -> "Please add at least one item."
            items.any { !it.isComplete } -> "Every item needs a description, quantity and rate."
            else -> null
        }
}

/** Converts between the scanned document, the review screen and the existing invoice form. */
object PoReviewMapper {

    /** The GST slabs offered by the invoice form. */
    val TAX_SLABS = listOf(5, 12, 18, 28)

    fun toReview(document: PoDocument, states: List<StateModel>): PoReview {

        val rates = document.items.mapNotNull { it.gstRate?.value }
            .ifEmpty { listOfNotNull(document.fields[PoField.GST_RATE]?.value) }
            .mapNotNull { it.toDoubleOrNull() }
            .distinct()
        val slab = rates.singleOrNull()?.let { rate -> TAX_SLABS.firstOrNull { it.toDouble() == rate } }

        val taxWarning = when {
            rates.size > 1 ->
                "Items have different GST rates, but an invoice supports one. Create separate invoices or choose a rate."

            rates.size == 1 && slab == null ->
                "The PO's GST rate (${document.fields[PoField.GST_RATE]?.value ?: rates.first()}%) is not available in the invoice form."

            else -> null
        }

        return PoReview(
            poNumber = ReviewField.of(
                document.fields[PoField.PO_NUMBER],
                missingNote = "PO number could not be read clearly, please enter it"
            ),
            poDate = ReviewField.of(document.fields[PoField.PO_DATE]),
            buyer = buyer(document, states),
            consignee = party(document.consignee, states),
            items = document.items.mapIndexed(::item),
            taxRate = slab,
            otherFields = document.fields - setOf(
                PoField.PO_NUMBER, PoField.PO_DATE, PoField.SIGNER_DESIGNATION, PoField.ORGANISATION
            ),
            warnings = document.warnings + listOfNotNull(taxWarning)
        )
    }

    fun toPrefill(review: PoReview): InvoicePrefill = InvoicePrefill(
        customer = CustomerFormState(
            name = review.buyer.name.value.trim(),
            phone = review.buyer.phone.value.trim(),
            address = review.buyer.address.value.trim(),
            gstin = review.buyer.gstin.value.trim(),
            state = review.buyer.state,
            consigneeState = ConsigneeFormState(
                Consgineename = review.consignee.name.value.trim(),
                Consgineephone = review.consignee.phone.value.trim(),
                Consigneeaddress = review.consignee.address.value.trim(),
                ConsigneeGstin = review.consignee.gstin.value.trim(),
                Consigneestate = review.consignee.state
            )
        ),
        // Invoice number, challan and dates are the seller's own: InvoiceViewModel.startNewInvoice fills them.
        order = OrderFormState(
            poNumber = review.poNumber.value.trim(),
            poDate = review.poDate.value
        ),
        items = review.items.map {
            InvoiceItem(
                name = it.description.value.trim(),
                qty = it.quantity.value.toDoubleOrNull() ?: 0.0,
                price = it.rate.value.toDoubleOrNull() ?: 0.0,
                unit = it.unit.value.trim().uppercase(),
                hsn = it.hsn.value.trim()
            )
        },
        taxRate = review.taxRate
    )

    /**
     * The bill is made out to the officer who signed the PO: the name is the
     * signer's designation, and the address is the organisation in the heading
     * with the city from the "From" section.
     */
    private fun buyer(document: PoDocument, states: List<StateModel>) = party(document.buyer, states).copy(
        name = ReviewField.of(
            document.fields[PoField.SIGNER_DESIGNATION],
            missingNote = "Signature designation not found, please enter it"
        ),
        address = ReviewField.of(
            buyerAddress(document.fields[PoField.ORGANISATION], document.buyer.city),
            missingNote = "Organisation name not found in the PO heading, please enter it"
        ),
        pin = ReviewField.of(document.buyer.pin)
    )

    /** "ORGANISATION, CITY". Without a readable city, the user is asked to add it. */
    private fun buyerAddress(organisation: Extracted?, city: Extracted?): Extracted? {

        val name = organisation?.run { copy(value = value.trim().uppercase(Locale.ENGLISH)) } ?: return null

        if (city == null) {
            return name.flag(FieldStatus.REVIEW, "City not found above the PIN code, please add it")
        }

        val place = city.value.uppercase(Locale.ENGLISH)

        return name.copy(
            // Some names already end with their city.
            value = if (name.value.endsWith(place)) name.value else "${name.value}, $place",
            confidence = minOf(name.confidence, city.confidence),
            status = maxOf(name.status, city.status),
            note = name.note ?: city.note,
            evidence = "${name.evidence}\n${city.evidence}"
        )
    }

    private fun party(party: PoParty, states: List<StateModel>) = ReviewParty(
        name = ReviewField.of(party.name),
        phone = ReviewField.of(party.phone),
        address = ReviewField.of(party.address),
        gstin = ReviewField.of(party.gstin),
        state = party.state?.let { found -> states.firstOrNull { it.stateName == found.value } }
    )

    private fun item(index: Int, item: PoItem) = ReviewItem(
        id = index,
        description = ReviewField.of(item.description, missingNote = "Description could not be read, please enter it"),
        hsn = ReviewField.of(item.hsn),
        quantity = ReviewField.of(item.quantity, missingNote = "Quantity could not be read, please enter it"),
        unit = ReviewField.of(item.unit),
        rate = ReviewField.of(item.rate, missingNote = "Rate could not be read, please enter it"),
        code = item.code?.value,
        printedAmount = item.amount?.value
    )
}
