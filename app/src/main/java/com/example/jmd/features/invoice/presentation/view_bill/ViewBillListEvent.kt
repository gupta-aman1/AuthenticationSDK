package com.example.jmd.features.invoice.presentation.view_bill

import com.example.jmd.features.invoice.domain.repository.model.Invoice

sealed class ViewBillListEvent {

    data class OnViewBillClick(val invoice: Invoice) : ViewBillListEvent()

    data class OnViewChallanClick(val invoice: Invoice) : ViewBillListEvent()

    data class OnViewCertificateClick(val invoice: Invoice) : ViewBillListEvent()

    data class OnEditClick(val invoice: Invoice) : ViewBillListEvent()
}
