package com.example.jmd.tdd.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "countries")
data class Country(
    @PrimaryKey
    val name: String,
    @ColumnInfo("drive_side") val driveSide:String
)