package com.example.jmd.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.jmd.database.entity.DatabaseModule
import com.example.jmd.features.invoice.InvoiceHtmlGenerator
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Version 7 ki asli file ko app ke apne [DatabaseModule] se kholta hai. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration7To8Test {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Schema exactly as Room created it in version 7. */
    private fun createVersion7() {

        val file = context.getDatabasePath("invoice_db").apply { parentFile!!.mkdirs() }

        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            listOf(
                "CREATE TABLE `invoice` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `invoiceNumber` TEXT NOT NULL, `invoiceDate` TEXT NOT NULL, `challanNumber` TEXT NOT NULL, `challanDate` TEXT NOT NULL, `poNumber` TEXT NOT NULL, `poDate` TEXT NOT NULL, `transportation` TEXT NOT NULL, `weightApprox` TEXT NOT NULL, `customerId` INTEGER NOT NULL, `consigneeId` INTEGER NOT NULL, `selectedTax` INTEGER NOT NULL, `subtotal` REAL NOT NULL, `tax` REAL NOT NULL, `taxType` TEXT NOT NULL, `isRoundOffEnabled` INTEGER NOT NULL, `roundOffAmount` REAL NOT NULL, `total` REAL NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customer`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`consigneeId`) REFERENCES `consignee`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX `index_invoice_customerId` ON `invoice` (`customerId`)",
                "CREATE INDEX `index_invoice_consigneeId` ON `invoice` (`consigneeId`)",
                "CREATE TABLE `customer` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `address` TEXT NOT NULL, `gstin` TEXT NOT NULL, `stateId` TEXT NOT NULL, `stateName` TEXT NOT NULL)",
                "CREATE TABLE `consignee` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `address` TEXT NOT NULL, `gstin` TEXT NOT NULL, `stateId` TEXT NOT NULL, `stateName` TEXT NOT NULL)",
                "CREATE TABLE `invoice_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `invoiceId` INTEGER NOT NULL, `name` TEXT NOT NULL, `qty` REAL NOT NULL, `price` REAL NOT NULL, `unit` TEXT NOT NULL, `hsn` TEXT NOT NULL, FOREIGN KEY(`invoiceId`) REFERENCES `invoice`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX `index_invoice_item_invoiceId` ON `invoice_item` (`invoiceId`)",
                "CREATE TABLE `countries` (`name` TEXT NOT NULL, `drive_side` TEXT NOT NULL, PRIMARY KEY(`name`))",
                "CREATE TABLE `profile` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `email` TEXT NOT NULL, `phone` TEXT NOT NULL, `bio` TEXT NOT NULL, `profileImageUrl` TEXT NOT NULL, PRIMARY KEY(`id`))",
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
                "INSERT INTO room_master_table (id,identity_hash) VALUES(42, '3aab2f93bbb248846fcfaa22fdded41a')",
                "INSERT INTO customer VALUES (1, 'RAM TRADERS', '', 'KANPUR', '', '09', 'Uttar Pradesh')",
                "INSERT INTO consignee VALUES (1, 'SHYAM STEEL', '', 'KANPUR', '', '09', 'Uttar Pradesh')",
                "INSERT INTO invoice VALUES (5, 'INV-5', '1/4/2026', 'INV-5', '1/4/2026', '', '', '', '', 1, 1, 18, 100.0, 18.0, 'CGST_SGST', 0, 0.0, 118.0)",
                "INSERT INTO invoice_item VALUES (1, 5, 'PIPE', 2.0, 50.0, 'NOS', '857')"
            ).forEach(db::execSQL)
            db.version = 7
        }
    }

    @Test
    fun `old invoices survive the update and can take charges`() = runTest {
        createVersion7()

        val database = DatabaseModule.provideDatabase(context)
        try {
            val dao = database.invoiceDao()
            val old = dao.getInvoices().single()

            assertThat(database.openHelper.readableDatabase.version).isEqualTo(8)
            assertThat(old.invoice.invoiceNumber).isEqualTo("INV-5")
            assertThat(old.invoice.total).isEqualTo(118.0)
            assertThat(old.customer?.name).isEqualTo("RAM TRADERS")
            assertThat(old.items.map { it.name }).containsExactly("PIPE")
            assertThat(old.charges).isEmpty()

            val html = InvoiceHtmlGenerator().generate(context, InvoiceMapper.toRequestFromDB(old))
            assertThat(html).contains("118.00")
            assertThat(html).doesNotContain("Taxable Amount")

            dao.insertCharges(listOf(InvoiceChargeEntity(invoiceId = 5, type = "FREIGHT", amount = 10.0)))
            assertThat(dao.getInvoiceById(5)!!.charges.map { it.type }).containsExactly("FREIGHT")
        } finally {
            database.close()
        }
    }
}
