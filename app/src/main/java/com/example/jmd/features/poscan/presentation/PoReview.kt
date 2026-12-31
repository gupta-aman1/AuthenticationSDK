package com.example.jmd.features.poscan.presentation

import androidx.annotation.StringRes
import com.example.core.localization.UiText
import com.example.core.model.StateModel
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceTax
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
import com.example.jmd.features.poscan.location.PinCodeStateFinder
import java.util.Locale

/** An editable value that remembers what was read from the PO. */
data class ReviewField(
    val value: String = "",
    val source: Extracted? = null,
    /** Shown while the field is empty, for values the user must then enter. */
    val missingNote: UiText? = null
) {

    val isEdited get() = value != source?.value.orEmpty()

    val needsReview
        get() = if (source == null) missingNote != null && value.isBlank()
        else !isEdited && source.status != FieldStatus.OK

    fun edit(value: String) = copy(value = value)

    companion object {
        fun of(source: Extracted?, missingNote: UiText? = null) =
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
    /** Printed on the PO. Used for a buyer with a PIN code only when the lookup gives no state. */
    val printedState: StateModel? = null,
    /** False for a state printed on the PO, saved with a customer or chosen by the user. */
    val isStateFromPin: Boolean = false,
    /** Where the state came from, or why it must be selected by hand. */
    val stateNote: UiText? = null
) {
    // The PIN code is not on the screen, so it cannot be marked there.
    val needsReview get() = listOf(name, phone, address, gstin).any { it.needsReview }
}

/** Buyer details that can be copied to the consignee. */
enum class BuyerLink(@param:StringRes val label: Int) {
    GSTIN(R.string.review_link_gstin),
    ADDRESS(R.string.review_link_address),
    STATE(R.string.review_link_state);

    /** Null when nothing is entered. */
    fun valueIn(party: ReviewParty): Any? = when (this) {
        GSTIN -> party.gstin.value.ifBlank { null }
        ADDRESS -> party.address.value.ifBlank { null }
        STATE -> party.state
    }

    fun copy(from: ReviewParty, to: ReviewParty): ReviewParty = when (this) {
        GSTIN -> to.copy(gstin = from.gstin)
        ADDRESS -> to.copy(address = from.address)
        STATE -> to.copy(state = from.state, isStateFromPin = from.isStateFromPin, stateNote = from.stateNote)
    }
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
    val warnings: List<UiText> = emptyList(),
    val customerMatches: List<CustomerSuggestion> = emptyList(),
    val existingInvoices: List<String> = emptyList(),
    /** The ticked "Set as Buyer" boxes, each with the consignee as it was before ticking. */
    val buyerLinks: Map<BuyerLink, ReviewParty> = emptyMap()
) {
    val fieldsToCheck: Int
        get() = listOf(poNumber, poDate).count { it.needsReview } +
                listOf(buyer, consignee).count { it.needsReview } +
                items.count { it.needsReview }

    /** Ticking copies the buyer's value; unticking brings back what the consignee had before. */
    fun setBuyerLink(link: BuyerLink, isLinked: Boolean): PoReview {

        val before = buyerLinks[link]

        return when {
            isLinked == (before != null) -> this
            before != null -> copy(
                // A value the user entered while the buyer was empty is not a copy.
                consignee = if (link.valueIn(consignee) == link.valueIn(buyer)) link.copy(before, consignee) else consignee,
                buyerLinks = buyerLinks - link
            )
            else -> copy(
                // An empty buyer field must not erase the consignee's.
                consignee = if (link.valueIn(buyer) == null) consignee else link.copy(buyer, consignee),
                buyerLinks = buyerLinks + (link to consignee)
            )
        }
    }

    /**
     * Applies a change and keeps ticked fields equal to the buyer's. Editing
     * a copied consignee field directly unticks its box, so the user's text stays.
     */
    fun edited(change: (PoReview) -> PoReview): PoReview {

        val after = change(this)

        return (buyerLinks.keys intersect after.buyerLinks.keys).fold(after) { review, link ->
            val source = link.valueIn(review.buyer)
            when {
                source != link.valueIn(buyer) -> review.copy(consignee = link.copy(review.buyer, review.consignee))
                source != null && link.valueIn(review.consignee) != source ->
                    review.copy(buyerLinks = review.buyerLinks - link)
                else -> review
            }
        }
    }
}

/** Converts between the scanned document, the review screen and the existing invoice form. */
object PoReviewMapper {

    fun toReview(document: PoDocument, states: List<StateModel>): PoReview {

        val rates = document.items.mapNotNull { it.gstRate?.value }
            .ifEmpty { listOfNotNull(document.fields[PoField.GST_RATE]?.value) }
            .mapNotNull { it.toDoubleOrNull() }
            .distinct()
        val slab = rates.singleOrNull()?.let { rate -> InvoiceTax.SLABS.firstOrNull { it.toDouble() == rate } }

        val taxWarning = when {
            rates.size > 1 ->
                UiText(R.string.review_warn_mixed_gst)

            rates.size == 1 && slab == null ->
                UiText(
                    R.string.review_warn_gst_unavailable,
                    document.fields[PoField.GST_RATE]?.value ?: rates.first()
                )

            else -> null
        }

        return PoReview(
            poNumber = ReviewField.of(
                document.fields[PoField.PO_NUMBER],
                missingNote = UiText(R.string.review_enter_po_number)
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
    private fun buyer(document: PoDocument, states: List<StateModel>) = party(document.buyer, states).let {
        // The state always comes from the PIN code when there is one.
        val hasPin = PinCodeStateFinder.isPinCode(document.buyer.pin?.value.orEmpty())
        if (hasPin) it.copy(state = null, printedState = it.state) else it
    }.copy(
        name = ReviewField.of(
            document.fields[PoField.SIGNER_DESIGNATION],
            missingNote = UiText(R.string.review_enter_designation)
        ),
        address = ReviewField.of(
            buyerAddress(document.fields[PoField.ORGANISATION], document.buyer.city),
            missingNote = UiText(R.string.review_enter_organisation)
        ),
        pin = ReviewField.of(document.buyer.pin)
    )

    /** "ORGANISATION, CITY". Without a readable city, the user is asked to add it. */
    private fun buyerAddress(organisation: Extracted?, city: Extracted?): Extracted? {

        val name = organisation?.run { copy(value = value.trim().uppercase(Locale.ENGLISH)) } ?: return null

        if (city == null) {
            return name.flag(FieldStatus.REVIEW, UiText(R.string.review_enter_city))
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
        description = ReviewField.of(item.description, missingNote = UiText(R.string.review_enter_description)),
        hsn = ReviewField.of(item.hsn),
        quantity = ReviewField.of(item.quantity, missingNote = UiText(R.string.review_enter_quantity)),
        unit = ReviewField.of(item.unit),
        rate = ReviewField.of(item.rate, missingNote = UiText(R.string.review_enter_rate)),
        code = item.code?.value,
        printedAmount = item.amount?.value
    )
}
