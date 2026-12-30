package de.chc.rechnung.restore

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The long step of a device that was last updated in December: schema 24 (719/720 of 06.12.) and schema 36 (743) straight to
 * today's. Three rows in EVERY table of the old version, three invoices with known totals and payments. Nothing may be lost,
 * no value may change, and numbers, totals and open amounts are what they were. Invented data only.
 */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class FromDecemberTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private val day = LocalDate.of(2026, 12, 1).toEpochDay()
    private val words = mapOf("status" to "FINALIZED", "taxStatus" to "PRIVATE", "taxRateType" to "ZERO", "defaultTaxRate" to "ZERO", "paymentType" to "TRANSFER",
        "mode" to "FULL_LAYOUT", "fieldPositionsJson" to "{}", "lineItemColumnsJson" to "[]", "numberSeries" to "R")

    /** One row for any table, by its columns: ids count, dates are days, texts name their place. */
    private fun fill(db: SQLiteDatabase, table: String, n: Int, own: Map<String, Any?>) {
        val values = LinkedHashMap<String, Any?>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1); val type = c.getString(2); val must = c.getInt(3) == 1
                if (table.startsWith("invoice") && name !in own && !c.isNull(4)) continue // choices of the app: as the old version set them
                values[name] = when {
                    name in own -> own[name]
                    name == "id" -> n
                    !must && name !in words -> null
                    name in words && type == "TEXT" -> words[name]
                    type == "TEXT" -> "TEST $table $name $n ä€"
                    type == "REAL" -> n + 0.25
                    name.endsWith("Id") -> n
                    name.endsWith("Date") || name == "date" || name == "deadline" || name == "validUntil" -> day + n
                    else -> 0
                }
            }
        }
        db.execSQL("INSERT INTO `$table` (${values.keys.joinToString { "`$it`" }}) VALUES (${values.keys.joinToString { "?" }})", values.values.toTypedArray())
    }

    private fun tables(db: SQLiteDatabase) = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        .filter { it !in setOf("android_metadata", "room_master_table", "sqlite_sequence") }
    private fun rows(db: SQLiteDatabase, t: String) = db.rawQuery("SELECT * FROM `$t` ORDER BY rowid", null).use { c ->
        buildList { while (c.moveToNext()) add((0 until c.columnCount).associate { c.getColumnName(it) to c.getString(it) }) } }
    private fun <T> open(name: String, block: (SQLiteDatabase) -> T) = SQLiteDatabase.openDatabase(app.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use(block)

    private fun straightOn(version: Int) = runBlocking<Unit> {
        val name = BackupService.DB_NAME
        app.database.close(); AppDatabase.closeAndReset(); app.deleteDatabase(name)
        helper.createDatabase(name, version).close()
        val before = open(name) { db ->
            db.execSQL("PRAGMA foreign_keys = OFF")
            for (t in tables(db)) { db.delete(t, null, null); for (n in 1..3) fill(db, t, n, when (t) {
                "invoices" -> mapOf("invoiceNumber" to "2026-00$n", "invoiceYear" to 2026, "invoiceSeq" to n, "templateId" to n, "invoiceDate" to day, "paymentTermsDays" to 14, "kleinunternehmerAtIssue" to 1)
                "invoice_line_items" -> mapOf("invoiceId" to n, "quantity" to 2.5 * n, "unitPriceNet" to 89.90, "position" to 0)
                "payments" -> mapOf("invoiceId" to n, "amount" to 100.0, "date" to day + 3)
                else -> emptyMap() }) }
            tables(db).associateWith { rows(db, it) }
        }
        AppDatabase.tryOpen(app, name)
        open(name) { db ->
            assertEquals(45, db.version)
            assertEquals("ok", db.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst(); it.getString(0) })
            val lost = mutableListOf<String>()
            for ((t, old) in before) {
                if (t !in tables(db)) { lost += "$t: table gone"; continue }
                val now = rows(db, t)
                if (now.size < old.size) lost += "$t: ${old.size} -> ${now.size} rows"
                for (o in old) { val m = now.firstOrNull { it["id"] == o["id"] }; if (m == null) { lost += "$t ${o["id"]}: gone"; continue }
                    for ((k, v) in o) if (k !in m) lost += "$t.$k: column gone" else if (m[k] != v) lost += "$t.$k: $v -> ${m[k]}" }
            }
            assertEquals("lost or changed", emptyList<String>(), lost.distinct())
        }
        val db = AppDatabase.getInstance(app); val lines = db.invoiceDao()
        val invoices = lines.getAll().sortedBy { it.id }
        assertEquals(listOf("2026-001", "2026-002", "2026-003"), invoices.map { it.invoiceNumber })
        assertEquals(List(3) { InvoiceStatus.FINALIZED }, invoices.map { it.status })
        assertEquals(listOf("224.75", "449.50", "674.25"), invoices.map { i -> TaxCalculator.totalsFor(i, lines.getWithLineItems(i.id)!!.lineItems).grossTotal.setScale(2).toPlainString() })
        assertEquals(listOf("124.75", "349.50", "574.25"), invoices.map { Reminders.openAmount(app, it.id, LocalDate.of(2027, 1, 20)).setScale(2).toPlainString() })
    }

    @Test fun from720() = straightOn(24)
    @Test fun from743() = straightOn(36)
}
