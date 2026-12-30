package com.example.jmd.features.poscan.domain

import androidx.annotation.StringRes
import com.example.core.localization.UiText
import com.example.jmd.R

enum class FieldStatus { OK, REVIEW, INVALID }

/** One value read from the PO, with where it came from and how far to trust it. */
data class Extracted(
    val value: String,
    val confidence: Float,
    val page: Int,
    val box: OcrBox?,
    val evidence: String,
    val status: FieldStatus = if (confidence >= REVIEW_BELOW) FieldStatus.OK else FieldStatus.REVIEW,
    val note: UiText? = null,
    /** The PO prints this value a second time, in words, and both agree. */
    val isConfirmed: Boolean = false
) {
    fun flag(status: FieldStatus, note: UiText) = copy(status = status, note = note)

    fun confirm() = copy(status = FieldStatus.OK, note = null, isConfirmed = true)

    companion object {
        const val REVIEW_BELOW = 0.80f
    }
}

enum class PoField(@param:StringRes val label: Int) {
    PO_NUMBER(R.string.field_po_number),
    PO_DATE(R.string.field_po_date),
    PO_REFERENCE(R.string.po_field_reference),
    TENDER_NUMBER(R.string.po_field_tender_number),
    CONTRACT_NUMBER(R.string.po_field_contract_number),
    PO_TYPE(R.string.po_field_type),
    ORDER_STATUS(R.string.po_field_order_status),
    DELIVERY_DATE(R.string.po_field_delivery_date),
    GST_RATE(R.string.po_field_gst_rate),
    TAXABLE_AMOUNT(R.string.taxable_amount),
    DISCOUNT(R.string.po_field_discount),
    CGST(R.string.po_field_cgst),
    SGST(R.string.po_field_sgst),
    IGST(R.string.po_field_igst),
    FREIGHT(R.string.po_field_freight),
    OTHER_CHARGES(R.string.po_field_other_charges),
    TOTAL_VALUE(R.string.po_field_total_value),
    ORGANISATION(R.string.po_field_organisation),
    PAYMENT_TERMS(R.string.po_field_payment_terms),
    DELIVERY_TERMS(R.string.po_field_delivery_terms),
    INSPECTION_AGENCY(R.string.po_field_inspection_agency),
    WARRANTY(R.string.po_field_warranty),
    SECURITY_DEPOSIT(R.string.po_field_security_deposit),
    SIGNED_BY(R.string.po_field_signed_by),
    SIGNER_DESIGNATION(R.string.po_field_signer_designation),
    SIGNATURE_DATE(R.string.po_field_signature_date)
}

data class PoParty(
    val name: Extracted? = null,
    val address: Extracted? = null,
    val city: Extracted? = null,
    val state: Extracted? = null,
    val pin: Extracted? = null,
    val gstin: Extracted? = null,
    val phone: Extracted? = null,
    val email: Extracted? = null
)

data class PoItem(
    val serial: Extracted? = null,
    val description: Extracted? = null,
    val code: Extracted? = null,
    val hsn: Extracted? = null,
    val quantity: Extracted? = null,
    val unit: Extracted? = null,
    val rate: Extracted? = null,
    val amount: Extracted? = null,
    val gstRate: Extracted? = null
)

data class PoDocument(
    val fields: Map<PoField, Extracted> = emptyMap(),
    val supplier: PoParty = PoParty(),
    val buyer: PoParty = PoParty(),
    val consignee: PoParty = PoParty(),
    val items: List<PoItem> = emptyList(),
    /** Total from a footer such as "Page 1/3". */
    val printedPageCount: Int? = null,
    /** Document-level problems the user should read before continuing. */
    val warnings: List<UiText> = emptyList()
)
