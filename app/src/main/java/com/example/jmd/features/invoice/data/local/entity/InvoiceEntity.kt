package com.example.jmd.features.invoice.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "invoice",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ConsigneeEntity::class,
            parentColumns = ["id"],
            childColumns = ["consigneeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerId"), Index("consigneeId")]
)
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val invoiceNumber: String,
    val invoiceDate: String,
    val challanNumber: String,
    val challanDate: String,
    val poNumber: String,
    val poDate: String,
    val transportation: String,
    val weightApprox: String,

    val customerId: Int,
    val consigneeId: Int,

    val selectedTax: Int,
    val subtotal: Double,
    val tax: Double,
    val taxType: String,
    val isRoundOffEnabled: Boolean = false,
    val roundOffAmount: Double = 0.0,
    val total: Double
)