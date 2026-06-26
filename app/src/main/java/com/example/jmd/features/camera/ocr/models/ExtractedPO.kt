package com.example.jmd.features.camera.ocr.models

data class ExtractedPO(
    val poNumber: String? = null,
    val poDate: String? = null,
    val railwayName: String? = null,
    val buyerAddress: String? = null,
    val buyerName: String? = null,
    val fromCity: String? = null,
    val consigneeName: String? = null,
    val description: String? = null,
    val itemQty: String? = null,
    val itemUnit: String? = null,
    val basicRate: String? = null,
    val totalValue: String? = null,
    val gst: String? = null
)