package com.example.jmd.features.invoice.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "invoice_charge",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId")]
)
data class InvoiceChargeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val invoiceId: Int,

    val type: String,
    val amount: Double
)
