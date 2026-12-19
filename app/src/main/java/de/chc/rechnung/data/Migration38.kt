package de.chc.rechnung.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 761 (M #46, Einkauf & Lager Part A): fields Kontor needs before launch so the later Einkauf module needs no data
 * change. Only new columns with defaults – existing data stays as it is (every contact a customer, every product sold).
 */
val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `contactRole` TEXT NOT NULL DEFAULT 'KUNDE'")
        db.execSQL("ALTER TABLE `products` ADD COLUMN `productUse` TEXT NOT NULL DEFAULT 'VERKAUF'")
        db.execSQL("ALTER TABLE `products` ADD COLUMN `purchasePriceNet` REAL")
        db.execSQL("ALTER TABLE `received_invoices` ADD COLUMN `sellerTaxId` TEXT NOT NULL DEFAULT ''")
    }
}
