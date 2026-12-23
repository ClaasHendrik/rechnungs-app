package de.chc.rechnung.restore

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.DueRule
import de.chc.rechnung.data.InstallmentInterval
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.data.UnitType
import java.io.File

/**
 * Helpers for the restore tests (C5): fill every table of any schema version with TEST rows, and read a database and
 * the app's files back as comparable values. Both work from the database itself, so a new table or column is covered
 * without touching the tests.
 */

/** Tables that belong to SQLite/Room/this device, not to the user's data. */
private val TECHNICAL = setOf("android_metadata", "room_master_table", "sqlite_sequence", "device_info")

fun SupportSQLiteDatabase.userTables(): List<String> =
    query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use { c ->
        buildList { while (c.moveToNext()) add(c.getString(0)) }
    }.filter { it !in TECHNICAL && !it.startsWith("sqlite_") }

private data class Column(val name: String, val type: String)

private fun SupportSQLiteDatabase.columns(table: String): List<Column> = query("PRAGMA table_info(`$table`)").use { c ->
    buildList { while (c.moveToNext()) add(Column(c.getString(1), c.getString(2).uppercase())) }
}

/** Enum columns get real enum names, so the app's own screens and exports can read the seeded rows. */
private fun enumValue(table: String, column: String, i: Int): String? {
    fun <E : Enum<E>> pick(v: Array<E>) = v[i % v.size].name
    return when (column) {
        "taxRate", "defaultTaxRate", "taxRateType" -> pick(TaxRateType.values())
        "taxStatus" -> pick(CustomerTaxStatus.values())
        "contactRole" -> pick(ContactRole.values())
        "productUse" -> pick(ProductUse.values())
        "mode" -> if (table == "invoice_templates") pick(TemplateMode.values()) else null
        "status" -> if (table == "invoices") pick(InvoiceStatus.values()) else null
        "paymentType" -> pick(PaymentType.values())
        "paymentTerms" -> pick(PaymentTerms.values())
        "installmentInterval" -> pick(InstallmentInterval.values())
        "invoiceKind" -> pick(InvoiceKind.values())
        "valueType" -> pick(CategoryValueType.values())
        "type" -> if (table == "units") pick(UnitType.values()) else null
        "interval" -> pick(RecurringInterval.values())
        "dueRule" -> pick(DueRule.values())
        else -> null
    }
}

/** Yes/no columns (stored as 0/1). */
private val FLAGS = setOf(
    "taxRelevant", "noHouseNumber", "isDraft", "mainIsDelivery", "isDefault", "deliveryAddressEnabled",
    "deliveryPostalConfirmed", "isImported", "kleinunternehmerAtIssue", "issuedEInvoice", "grossPricing",
    "deductionsCombined", "fixedDueDate", "isCreditNote", "paid", "isCustom", "active", "siteAddressEnabled",
    "billable", "inputTaxDeductible", "isDelivery", "preferred", "tracked", "suggested", "phoneCalendar"
)

/**
 * Two rows in every user table, every column set (nullable ones too). Row i has id i and every `…Id` column points
 * to i, so links between tables stay valid. Triggers are paused: the seeding is not a user action.
 */
fun seedEveryTable(db: SupportSQLiteDatabase) = unguarded(db) {
    for (table in db.userTables()) {
        db.execSQL("DELETE FROM `$table`")
        val cols = db.columns(table)
        for (i in 1..2) {
            val values = cols.map { c ->
                enumValue(table, c.name, i) ?: when {
                    c.name in FLAGS -> (i % 2).toLong()
                    c.name == "id" || (c.name.endsWith("Id") && c.type == "INTEGER") -> i.toLong()
                    c.type == "INTEGER" -> 20_000L + i
                    c.type == "REAL" -> 12.25 * i
                    else -> "TEST-${c.name}-$i"
                }
            }
            db.execSQL(
                "INSERT INTO `$table` (${cols.joinToString { "`${it.name}`" }}) VALUES (${cols.joinToString { "?" }})",
                values.toTypedArray()
            )
        }
    }
}

/** Runs [block] without triggers and foreign-key checks (test setup only); both are back afterwards. */
fun unguarded(db: SupportSQLiteDatabase, block: () -> Unit) {
    val keys = db.query("PRAGMA foreign_keys").use { c -> c.moveToFirst(); c.getInt(0) }
    db.execSQL("PRAGMA foreign_keys = OFF")
    val triggers = db.query("SELECT name, sql FROM sqlite_master WHERE type = 'trigger'").use { c ->
        buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) }
    }
    triggers.forEach { db.execSQL("DROP TRIGGER `${it.first}`") }
    block()
    triggers.forEach { db.execSQL(it.second) }
    db.execSQL("PRAGMA foreign_keys = $keys")
}

/** table → rows as column → value, sorted; [only] restricts to these tables and columns (for older schemas). */
fun dumpTables(db: SupportSQLiteDatabase, only: Map<String, List<String>>? = null): Map<String, List<String>> =
    (only?.keys ?: db.userTables().toSet()).sorted().associateWith { table ->
        val cols = only?.get(table) ?: db.columns(table).map { it.name }
        db.query("SELECT ${cols.joinToString { "`$it`" }} FROM `$table`").use { c ->
            buildList {
                while (c.moveToNext()) add(cols.indices.joinToString("|") { n -> "${cols[n]}=" + value(c, n) })
            }.sorted()
        }
    }

fun columnsByTable(db: SupportSQLiteDatabase): Map<String, List<String>> =
    db.userTables().associateWith { t -> db.columns(t).map { it.name } }

private fun value(c: Cursor, i: Int): String = when (c.getType(i)) {
    Cursor.FIELD_TYPE_NULL -> "∅"
    Cursor.FIELD_TYPE_BLOB -> c.getBlob(i).joinToString("") { "%02x".format(it) }
    else -> c.getString(i)
}

/** Folders of filesDir that a restore leaves alone by design (see BackupService). */
private val NOT_BACKED_UP = setOf("datastore", "backups", "restore_tmp", "profileInstalled", "protokoll", "pc_export")

/** Every backed-up file as path → content (hex, so a difference is shown). */
fun dumpFiles(app: RechnungApp): Map<String, String> = app.filesDir.walkTopDown()
    .filter { it.isFile && it.relativeTo(app.filesDir).invariantSeparatorsPath.substringBefore('/') !in NOT_BACKED_UP }
    .associate { it.relativeTo(app.filesDir).invariantSeparatorsPath to it.readBytes().joinToString("") { b -> "%02x".format(b) } }
    .toSortedMap()

/** Binary content in every folder the app keeps files in (receipts, scans, archived PDFs, Vordruck, incoming). */
fun seedFiles(app: RechnungApp, tag: String) {
    listOf(
        "belege/TEST-beleg-1.jpg", "belege/TEST-kontoauszug.pdf", "imported_invoices/TEST-scan.pdf",
        "issued/TEST-2026-001.pdf", "issued/TEST-2026-001.xml", "received_invoices/TEST-eingang.xml",
        "vordruck_backgrounds/template_1.png", "TEST-root.bin"
    ).forEach { path ->
        File(app.filesDir, path).apply { parentFile?.mkdirs() }.writeBytes((tag + path).toByteArray() + ByteArray(256) { it.toByte() })
    }
}

/** A finished backup file of the current state, as the app writes it. */
suspend fun backupFile(app: RechnungApp, password: String?): File =
    File.createTempFile("backup", ".test", app.cacheDir).also { f -> de.chc.rechnung.domain.backup.BackupService.collect(app).use { de.chc.rechnung.domain.backup.BackupService.writeChecked(it, f, password) } }

/** Opens a backup file the way the restore screen does. */
fun opened(app: RechnungApp, file: File, password: String?): de.chc.rechnung.domain.backup.BackupContents =
    (de.chc.rechnung.domain.backup.BackupService.inspect(app, file, password) as de.chc.rechnung.domain.backup.BackupService.Inspection.Ok).contents
