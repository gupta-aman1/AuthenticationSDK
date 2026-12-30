package com.example.jmd.features.invoice.export

enum class DocumentType(val filePrefix: String) {
    TAX_INVOICE("Tax_Invoice"),
    CHALLAN("Challan"),
    GUARANTEE("Guarantee");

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
