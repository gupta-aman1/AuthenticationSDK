package com.example.jmd.database.entity

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds additional charges. Existing tables are untouched; old invoices simply have no charges. */
val MIGRATION_7_8 = object : Migration(7, 8) {

    override fun migrate(db: SupportSQLiteDatabase) {

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `invoice_charge` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`invoiceId` INTEGER NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`amount` REAL NOT NULL, " +
                    "FOREIGN KEY(`invoiceId`) REFERENCES `invoice`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_invoice_charge_invoiceId` " +
                    "ON `invoice_charge` (`invoiceId`)"
        )
    }
}
