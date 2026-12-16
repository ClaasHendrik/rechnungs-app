package de.chc.rechnung.data

import android.content.Context
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.security.SecureRandom

/**
 * Level B change stamps (schema 25, Claas "Go" 06.12.2026; desktop request Level B items 1–3).
 *
 * Customers and receipts (`rev`, `changedAt`, `changedBy`) and the internal notes on invoices / offers / orders
 * (`internalNoteRev`, `internalNoteChangedAt`, `internalNoteChangedBy`) carry a revision counter plus "last changed
 * when, on which device". The tablet later uses them to tell "changed only on the PC" from "changed on both sides".
 *
 * They are kept by **SQLite triggers**, not by the Kotlin code, so every write path (Room @Upsert, raw SQL, a
 * future change-file import) is covered and no screen can forget it:
 *  - insert → rev 1 (notes: only when the note is not empty; an inserted copy that already has a rev gets rev + 1);
 *  - update that changes a tracked column → rev + 1, now, this device;
 *  - update that changes nothing tracked but carries stale stamps (a Kotlin copy of an old object) → stamps restored.
 * `changedAt` is epoch milliseconds (UTC). The device is `device_info.writingAs` if set (applying another device's
 * changes), else `device_info.deviceId` (this installation, see [deviceId]).
 */
object ChangeStamps {

    private const val PREFS = "device"
    private const val KEY_ID = "deviceId"

    /** Stable id of this installation ("android-" + 8 hex). Kept in SharedPreferences, so it never travels in a backup. */
    fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_ID, null)?.let { return it }
        val id = "android-" + ByteArray(4).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY_ID, id).apply()
        return id
    }

    fun callback(context: Context) = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) { createTriggers(db); GobdGuards.create(db) }
        override fun onOpen(db: SupportSQLiteDatabase) {
            // 727: a restored database may not carry foreign triggers (review M1); then (re)create ours.
            GobdGuards.dropForeignTriggers(db)
            // Also repairs a database restored from a backup made before the triggers existed.
            createTriggers(db)
            // 730: drop + create, so a changed guard definition (new frozen column) reaches existing databases.
            GobdGuards.drop(db)
            GobdGuards.create(db)
            db.execSQL("INSERT OR REPLACE INTO device_info (id, deviceId, writingAs) VALUES (1, ?, NULL)", arrayOf<Any>(deviceId(context)))
        }
    }

    private const val NOW = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
    private const val DEVICE = "COALESCE((SELECT COALESCE(writingAs, deviceId) FROM device_info WHERE id = 1), '')"

    /** Tracked columns: every content column, without id, stamps and pure bookkeeping (createdAt, exportedAt). */
    val CUSTOMER_COLUMNS = listOf("name", "street", "houseNumber", "postalCode", "city", "country", "email", "phone", "vatId",
        "taxStatus", "taxRelevant", "notes", "customerNumber", "buyerReference", "noHouseNumber", "isDraft", "federalState")
    val EXPENSE_COLUMNS = listOf("date", "supplier", "receiptNumber", "gross", "taxRate", "category", "paidWith", "note", "fileName", "inputTaxDeductible")

    fun createTriggers(db: SupportSQLiteDatabase) {
        rowTriggers(db, "customers", CUSTOMER_COLUMNS)
        rowTriggers(db, "expenses", EXPENSE_COLUMNS)
        for (t in listOf("invoices", "offers", "orders")) noteTriggers(db, t)
    }

    private fun changed(cols: List<String>) = cols.joinToString(" OR ") { "NEW.`$it` IS NOT OLD.`$it`" }

    /** Columns of [table] as they exist right now — a migration step from an older schema must not reference later columns. */
    private fun existing(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(`$table`)").use { c -> buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }

    private fun rowTriggers(db: SupportSQLiteDatabase, table: String, all: List<String>) {
        val present = existing(db, table)
        val cols = all.filter { it in present }
        // NEW.rev <= OLD.rev: a stale copy never carries a higher rev, while the triggers' own updates always raise it –
        // so this trigger never undoes them (Android's SQLite runs triggers recursively).
        val stale = "NEW.rev <= OLD.rev AND (NEW.rev IS NOT OLD.rev OR NEW.changedAt IS NOT OLD.changedAt OR NEW.changedBy IS NOT OLD.changedBy)"
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_insert AFTER INSERT ON `$table` BEGIN " +
            "UPDATE `$table` SET rev = NEW.rev + 1, changedAt = $NOW, changedBy = $DEVICE WHERE id = NEW.id; END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_update AFTER UPDATE ON `$table` WHEN ${changed(cols)} BEGIN " +
            "UPDATE `$table` SET rev = OLD.rev + 1, changedAt = $NOW, changedBy = $DEVICE WHERE id = NEW.id; END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_keep AFTER UPDATE ON `$table` WHEN NOT (${changed(cols)}) AND $stale BEGIN " +
            "UPDATE `$table` SET rev = OLD.rev, changedAt = OLD.changedAt, changedBy = OLD.changedBy WHERE id = NEW.id; END")
    }

    private fun noteTriggers(db: SupportSQLiteDatabase, table: String) {
        val stale = "NEW.internalNoteRev <= OLD.internalNoteRev AND (NEW.internalNoteRev IS NOT OLD.internalNoteRev OR NEW.internalNoteChangedAt IS NOT OLD.internalNoteChangedAt OR NEW.internalNoteChangedBy IS NOT OLD.internalNoteChangedBy)"
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_note_insert AFTER INSERT ON `$table` WHEN NEW.internalNote <> '' BEGIN " +
            "UPDATE `$table` SET internalNoteRev = NEW.internalNoteRev + 1, internalNoteChangedAt = $NOW, internalNoteChangedBy = $DEVICE WHERE id = NEW.id; END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_note_update AFTER UPDATE ON `$table` WHEN NEW.internalNote IS NOT OLD.internalNote BEGIN " +
            "UPDATE `$table` SET internalNoteRev = OLD.internalNoteRev + 1, internalNoteChangedAt = $NOW, internalNoteChangedBy = $DEVICE WHERE id = NEW.id; END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS stamp_${table}_note_keep AFTER UPDATE ON `$table` WHEN NEW.internalNote IS OLD.internalNote AND $stale BEGIN " +
            "UPDATE `$table` SET internalNoteRev = OLD.internalNoteRev, internalNoteChangedAt = OLD.internalNoteChangedAt, internalNoteChangedBy = OLD.internalNoteChangedBy WHERE id = NEW.id; END")
    }
}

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
