package com.example.jmd.features.invoice.presentation.view_bill

sealed class ViewBillListAction {

    data class OpenBill(val invoiceNumber: String) : ViewBillListAction()

    data class OpenChallan(val invoiceNumber: String) : ViewBillListAction()

    data class OpenCertificate(val invoiceNumber: String) : ViewBillListAction()

    data class OpenEdit(val invoiceId: Int) : ViewBillListAction()

    data class ShowError(val message: String) : ViewBillListAction()
}
