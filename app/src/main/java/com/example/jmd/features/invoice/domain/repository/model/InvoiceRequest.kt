package com.example.jmd.features.invoice.domain.repository.model

import kotlinx.serialization.Serializable

@Serializable
data class InvoiceRequest(
    val invoiceNo: String,
    val invoiceDate: String,
    val lastInvoiceNo: String,
    val lastInvoiceDate: String,

    val buyer: Party,
    val consignee: Consignee,

    val items: List<ItemRequest>,

    val purchaseOrderNo: String,
    val purchaseOrderDate: String,

    val deliveryChallanNo: String,
    val deliveryChallanDate: String,

    val transportation: String,
    val weightApprox: String,

    val taxType: String,
    val taxSlab: Int,
    val isRoundOffEnabled: Boolean = false,
    val roundOffAmount: Double = 0.0,
    val invoiceTotal: Double,
    val charges: List<AdditionalCharge> = emptyList(),
)

@Serializable
data class Party(
    val name: String,
    val address: String,
    val gstin: String,
    val state: String,
    val stateId: String
)

@Serializable
data class Consignee(
    val name: String,
    val address: String,
    val gstin: String,
    val state: String,
    val sameAsBuyer: Boolean,
    val stateId: String,
    val phone: String = ""
)

@Serializable
data class ItemRequest(
    val description: String,
    val hsnCode: String,
    val quantity: Double,
    val unit: String,
    val rate: Double
)