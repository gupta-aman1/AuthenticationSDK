package com.example.jmd.features.poscan.domain

enum class FieldStatus { OK, REVIEW, INVALID }

/** One value read from the PO, with where it came from and how far to trust it. */
data class Extracted(
    val value: String,
    val confidence: Float,
    val page: Int,
    val box: OcrBox?,
    val evidence: String,
    val status: FieldStatus = if (confidence >= REVIEW_BELOW) FieldStatus.OK else FieldStatus.REVIEW,
    val note: String? = null,
    /** The PO prints this value a second time, in words, and both agree. */
    val isConfirmed: Boolean = false
) {
    fun flag(status: FieldStatus, note: String) = copy(status = status, note = note)

    fun confirm() = copy(status = FieldStatus.OK, note = null, isConfirmed = true)

    companion object {
        const val REVIEW_BELOW = 0.80f
    }
}

enum class PoField(val label: String) {
    PO_NUMBER("PO Number"),
    PO_DATE("PO Date"),
    PO_REFERENCE("PO Reference"),
    TENDER_NUMBER("Tender Number"),
    CONTRACT_NUMBER("Contract Number"),
    PO_TYPE("PO Type"),
    ORDER_STATUS("Order Status"),
    DELIVERY_DATE("Delivery Date"),
    GST_RATE("GST Rate (%)"),
    TAXABLE_AMOUNT("Taxable Amount"),
    DISCOUNT("Discount"),
    CGST("CGST"),
    SGST("SGST"),
    IGST("IGST"),
    FREIGHT("Freight Charges"),
    OTHER_CHARGES("Other Charges"),
    TOTAL_VALUE("Total Order Value"),
    ORGANISATION("Organisation"),
    PAYMENT_TERMS("Payment Terms"),
    DELIVERY_TERMS("Delivery Terms"),
    INSPECTION_AGENCY("Inspection Agency"),
    WARRANTY("Warranty Period"),
    SECURITY_DEPOSIT("Security Deposit"),
    SIGNED_BY("Digitally Signed By"),
    SIGNER_DESIGNATION("Signature Designation"),
    SIGNATURE_DATE("Signature Date")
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
    val warnings: List<String> = emptyList()
)
