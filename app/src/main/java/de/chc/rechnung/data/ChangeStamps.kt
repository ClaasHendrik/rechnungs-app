package de.chc.rechnung.data

import android.content.Context
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.security.SecureRandom


/**
 * Schema 25 (build 721, Level B items 1–3): change stamps on customers and receipts, internal notes (with stamps) on
 * invoices / offers / orders, receipt export mark + correction log, device_info. Existing rows start at rev 0
 * ("never changed since stamps exist"); the first change makes them rev 1.
 */
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (t in listOf("customers", "expenses")) {
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `rev` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `changedAt` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `changedBy` TEXT NOT NULL DEFAULT ''")
        }
        db.execSQL("ALTER TABLE `expenses` ADD COLUMN `exportedAt` INTEGER")
        for (t in listOf("invoices", "offers", "orders")) {
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `internalNote` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `internalNoteRev` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `internalNoteChangedAt` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `internalNoteChangedBy` TEXT NOT NULL DEFAULT ''")
        }
        db.execSQL("CREATE TABLE IF NOT EXISTS `device_info` (`id` INTEGER NOT NULL, `deviceId` TEXT NOT NULL, `writingAs` TEXT, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `expense_corrections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `expenseId` INTEGER NOT NULL, `field` TEXT NOT NULL, `oldValue` TEXT NOT NULL, `newValue` TEXT NOT NULL, `at` INTEGER NOT NULL, `device` TEXT NOT NULL, `reason` TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_corrections_expenseId` ON `expense_corrections` (`expenseId`)")
        ChangeStamps.createTriggers(db)
    }
}

/** 722: "Meine Eingabe ist richtig" for addresses the PLZ directory does not confirm (customer + delivery addresses). */
val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `postalConfirmed` TEXT NOT NULL DEFAULT ''")
        for (t in listOf("invoices", "offers", "orders")) {
            db.execSQL("ALTER TABLE `$t` ADD COLUMN `deliveryPostalConfirmed` TEXT NOT NULL DEFAULT ''")
        }
    }
}

/**
 * 0.9.10 (F2): product "Warengruppe". The four delivery-zone products of
 * [de.chc.rechnung.domain.Lieferzonen] start in the group "Lieferung".
 */
val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `products` ADD COLUMN `catalogGroup` TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            "UPDATE `products` SET `catalogGroup` = 'Lieferung' WHERE `name` IN (" +
                de.chc.rechnung.domain.Lieferzonen.ZONES.joinToString(",") { "'" + it.replace("'", "''") + "'" } + ")"
        )
    }
}
