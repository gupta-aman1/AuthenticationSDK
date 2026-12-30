package com.example.jmd.features.invoice.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity

data class InvoiceWithFullData(

    @Embedded val invoice: InvoiceEntity,

    @Relation(
        parentColumn = "customerId",
        entityColumn = "id"
    )
    val customer: CustomerEntity?,

    @Relation(
        parentColumn = "consigneeId",
        entityColumn = "id"
    )
    val consignee: ConsigneeEntity?,

    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val items: List<InvoiceItemEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val charges: List<InvoiceChargeEntity>
)