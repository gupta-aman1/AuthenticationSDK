package com.example.jmd.features.invoice.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "consignee")
data class ConsigneeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val phone: String,
    val address: String,
    val gstin: String,
    val stateId: String,
    val stateName: String,
)