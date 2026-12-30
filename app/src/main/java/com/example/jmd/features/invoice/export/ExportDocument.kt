package com.example.jmd.features.invoice.export

import androidx.annotation.StringRes
import com.example.jmd.R

/** [label] is for messages in the app only, never for the document itself. */
enum class DocumentType(val filePrefix: String, @param:StringRes val label: Int) {
    TAX_INVOICE("Tax_Invoice", R.string.document_tax_invoice),
    CHALLAN("Challan", R.string.document_challan),
    GUARANTEE("Guarantee", R.string.document_guarantee);

    companion object {
        /** Same mapping as ViewBillListViewModel.generateInvoiceHtml. */
        fun fromRoute(type: String?) = when (type) {
            "bill" -> TAX_INVOICE
            "challan" -> CHALLAN
            else -> GUARANTEE
        }
    }
}

/** A document as it is shown in the preview. [html] is exported exactly as it is. */
data class ExportDocument(val type: DocumentType, val invoiceNumber: String, val html: String) {

    /** Without extension. Invoice numbers can contain "/", which a file name cannot. */
    val name: String
        get() {
            val number = invoiceNumber.trim().replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "-")
            return if (number.isEmpty()) type.filePrefix else "${type.filePrefix}_$number"
        }

    val fileName: String get() = "$name.pdf"
}
