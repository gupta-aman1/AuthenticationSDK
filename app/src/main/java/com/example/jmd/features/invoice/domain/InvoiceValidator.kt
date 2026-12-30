package com.example.jmd.features.invoice.domain

import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.domain.repository.model.InvoiceTax
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

/** Mandatory details of a bill, and the step where each one is entered. */
enum class InvoiceField(val label: String, val step: InvoiceStep) {
    BUYER_NAME("Buyer Name", InvoiceStep.CUSTOMER),
    BUYER_ADDRESS("Buyer Address", InvoiceStep.CUSTOMER),
    BUYER_STATE("Buyer State", InvoiceStep.CUSTOMER),
    CONSIGNEE_NAME("Consignee Name", InvoiceStep.CUSTOMER),
    CONSIGNEE_ADDRESS("Consignee Address", InvoiceStep.CUSTOMER),
    CONSIGNEE_STATE("Consignee State", InvoiceStep.CUSTOMER),
    PO_NUMBER("PO Number", InvoiceStep.ORDER_DETAILS),
    PO_DATE("PO Date", InvoiceStep.ORDER_DETAILS),
    ITEMS("Items (no item added)", InvoiceStep.ITEMS),
    ITEM_DESCRIPTION("Description", InvoiceStep.ITEMS),
    ITEM_HSN("HSN/SAC", InvoiceStep.ITEMS),
    ITEM_UNIT("Unit", InvoiceStep.ITEMS),
    ITEM_QUANTITY("Quantity", InvoiceStep.ITEMS),
    ITEM_RATE("Rate", InvoiceStep.ITEMS),
    GST_RATE("GST Rate (all items)", InvoiceStep.ITEMS)
}

data class InvoiceProblem(
    val field: InvoiceField,
    /** Null for fields that do not belong to one item. */
    val itemIndex: Int? = null,
    /** False when something is entered but is not valid. */
    val isMissing: Boolean = true
) {
    val step get() = field.step

    /** "Buyer State", "Item 2 – HSN/SAC" or "PO Number (not valid)". */
    val label
        get() = (if (itemIndex == null) "" else "Item ${itemIndex + 1} – ") + field.label +
                (if (isMissing) "" else " (not valid)")

    /** Shown under the field. */
    val message
        get() = when {
            isMissing -> "Required"
            field == InvoiceField.PO_NUMBER -> "Only digits are allowed"
            else -> "Not valid"
        }
}

/**
 * The one check before a bill is generated. Manual and PO scan bills use the
 * same form, so both come through here.
 */
object InvoiceValidator {

    /** Everything missing or invalid, in the order of the steps; empty when the bill is complete. */
    fun validate(form: InvoiceFormState): List<InvoiceProblem> = buildList {

        val buyer = form.customer
        text(InvoiceField.BUYER_NAME, buyer.name)
        text(InvoiceField.BUYER_ADDRESS, buyer.address)
        state(InvoiceField.BUYER_STATE, buyer.state, form.stateList)

        // Same as buyer: these fields are hidden and copied from the buyer.
        if (!buyer.isSameAsBuyer) {
            val consignee = buyer.consigneeState
            text(InvoiceField.CONSIGNEE_NAME, consignee.Consgineename)
            text(InvoiceField.CONSIGNEE_ADDRESS, consignee.Consigneeaddress)
            state(InvoiceField.CONSIGNEE_STATE, consignee.Consigneestate, form.stateList)
        }

        val poNumber = form.order.poNumber.trim()
        check(InvoiceField.PO_NUMBER, poNumber.isEmpty(), poNumber.all { it in '0'..'9' })
        check(InvoiceField.PO_DATE, form.order.poDate.isBlank(), isDate(form.order.poDate.trim()))

        if (form.items.isEmpty()) add(InvoiceProblem(InvoiceField.ITEMS))
        form.items.forEachIndexed { index, item -> item(index, item) }

        check(InvoiceField.GST_RATE, (form.selectedTax ?: 0) == 0, form.selectedTax in InvoiceTax.SLABS)
    }

    private fun MutableList<InvoiceProblem>.item(index: Int, item: InvoiceItem) {
        text(InvoiceField.ITEM_DESCRIPTION, item.name, index)
        text(InvoiceField.ITEM_HSN, item.hsn, index)
        text(InvoiceField.ITEM_UNIT, item.unit, index)
        amount(InvoiceField.ITEM_QUANTITY, item.qty, index)
        // The item form accepts no zero rate, so 0 means the rate was never entered.
        amount(InvoiceField.ITEM_RATE, item.price, index)
    }

    private fun MutableList<InvoiceProblem>.text(field: InvoiceField, value: String, index: Int? = null) =
        check(field, value.isBlank(), true, index)

    private fun MutableList<InvoiceProblem>.amount(field: InvoiceField, value: Double, index: Int) =
        check(field, value == 0.0, value > 0 && value.isFinite(), index)

    private fun MutableList<InvoiceProblem>.state(field: InvoiceField, value: StateModel?, states: List<StateModel>) =
        check(field, value == null, states.any { it.stateCode == value?.stateCode })

    private fun MutableList<InvoiceProblem>.check(
        field: InvoiceField,
        isMissing: Boolean,
        isValid: Boolean,
        index: Int? = null
    ) {
        if (isMissing || !isValid) add(InvoiceProblem(field, index, isMissing))
    }

    /** Dates are stored as "d/M/yyyy". */
    private fun isDate(value: String): Boolean {
        if (!DATE.matches(value)) return false
        val format = SimpleDateFormat("d/M/yyyy", Locale.ENGLISH).apply { isLenient = false }
        return format.parse(value, ParsePosition(0)) != null
    }

    private val DATE = Regex("""\d{1,2}/\d{1,2}/\d{4}""")
}
