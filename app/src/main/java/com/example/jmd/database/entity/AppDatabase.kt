package com.example.jmd.database.entity

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.jmd.features.invoice.data.local.dao.InvoiceDao
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.profile.data.local.dao.ProfileDao
import com.example.jmd.features.profile.data.local.entity.ProfileEntity
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.db.CountryRoomDao
import com.example.jmd.tdd.model.Country

@Database(
    entities = [InvoiceEntity::class,
        CustomerEntity::class,
        ConsigneeEntity::class,
        InvoiceItemEntity::class,
        InvoiceChargeEntity::class,
        Country::class,
        ProfileEntity::class],
    version = 8
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun invoiceDao(): InvoiceDao

    abstract fun countryDao(): CountryRoomDao
    abstract fun profileDao(): ProfileDao
}