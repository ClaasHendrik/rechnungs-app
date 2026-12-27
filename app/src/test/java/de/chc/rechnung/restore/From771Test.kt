package de.chc.rechnung.restore

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Schema 45 on data really written by version 771 (made by docs/testing/exc2-checks/WriteBackupsOf771Test.kt in its source):
 * 16 invoices with one payment and in instalments, 24 letters of all three stages, payments, one taken back, one invoice
 * cancelled. Every row and value stays, the new columns are empty, and every old letter is drawn as 771 drew it,
 * but for the first sentence of the first two stages, which is new in 772.
 */
private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private fun file(name: String) = File(app.cacheDir, name).apply { writeBytes(Sheet::class.java.getResourceAsStream("/from771/$name")!!.readBytes()) }
private val newColumns = mapOf("reminders" to listOf("firstInstallment", "laterAmount"))

/** table → rows as column → value, read without the app. */
private fun plain(db: SQLiteDatabase): Map<String, List<Map<String, String?>>> {
    fun texts(sql: String) = db.rawQuery(sql, null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
    return texts("SELECT name FROM sqlite_master WHERE type = 'table'").filter { it !in setOf("android_metadata", "room_master_table", "sqlite_sequence") }.associateWith { t ->
        db.rawQuery("SELECT * FROM `$t` ORDER BY rowid", null).use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).associate { i -> c.getColumnName(i) to if (c.getType(i) == android.database.Cursor.FIELD_TYPE_BLOB) c.getBlob(i).joinToString("") { b -> "%02x".format(b) } else c.getString(i) }) } } }
}
private fun <T> open(f: File, block: (SQLiteDatabase) -> T): T = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use(block)
/** The database as 771 wrote it, taken out of its backup. */
private fun of771(name: String): File = app.getDatabasePath(name).also { f -> f.parentFile!!.mkdirs(); opened(app, file("offen.zip"), null).use { b -> b.database.open().use { i -> f.outputStream().use { i.copyTo(it) } } } }

/** As before: same tables, same rows, same values; only the new columns came, all empty. */
private fun sameAsBefore(before: Map<String, List<Map<String, String?>>>, after: Map<String, List<Map<String, String?>>>, but: String = "") {
    assertEquals(before.keys, after.keys)
    for ((t, rows) in before) if (t != but) {
        val now = after.getValue(t); assertEquals("$t: number of rows", rows.size, now.size)
        rows.zip(now).forEachIndexed { i, (a, b) ->
            assertEquals("$t: new columns", newColumns[t].orEmpty().toSet().takeIf { rows.isNotEmpty() }, b.keys - a.keys); assertEquals("$t, row ${i + 1}", a, b.filterKeys { it in a.keys })
            if (t == "reminders") assertEquals("$t, row ${i + 1}, new columns", listOf(null, 0.0), listOf(b["firstInstallment"], b["laterAmount"]!!.toDouble()))
        }
    }
}

private class Sheet : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
    val out = StringBuilder()
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) { out.append("$x $y ${paint.textSize} $text\n") }
    override fun drawLine(a: Float, b: Float, c: Float, d: Float, paint: Paint) { out.append("$a $b $c $d line\n") }
}

/** The text of a letter without places and line breaks. */
private fun words(letter: String) = letter.lines().drop(1).filter { it.isNotEmpty() && !it.endsWith(" line") }.joinToString(" ") { it.split(" ", limit = 4)[3] }

/** 772 has a new first sentence in „Zahlungserinnerung“ and „1. Mahnung“; every other word of those letters is still the one of 771. */
private fun withTheSentenceOf772(old: String, level: Int): String {
    val (was, now) = if (level == 1) Regex("ist bis heute keine vollständige Zahlung eingegangen\\.") to { _: MatchResult -> "fehlen uns noch Zahlungen von Ihnen." }
    else Regex("leider konnten wir (trotz unserer .+? )?noch keinen vollständigen Zahlungseingang für (die Rechnung Nr\\. \\S+ vom \\S+) feststellen\\.") to { m: MatchResult -> "leider fehlen uns ${m.groupValues[1].ifEmpty { null }?.plus("weiterhin") ?: "noch"} Zahlungen für ${m.groupValues[2]}." }
    assertEquals("the sentence of 771 in: $old", 1, was.findAll(old).count()); return was.replace(old, now)
}

/** Every letter of 771: the „2. Mahnung“ word by word and each at its place, the two before it word by word but for the new sentence. */
private suspend fun lettersAsBefore() {
    val old = file("letters.txt").readText().split("=== ").drop(1); assertEquals(24, old.size)
    for (o in old) { val (id, number) = o.split(" "); val r = app.database.reminderDao().getById(id.toLong())!!; val (data, before) = ReminderPdfRenderer.load(app, r)
        val now = "$id ${data.invoiceNumberOrDraftLabel} ${r.level} ${r.date}\n" + Sheet().also { ReminderPdfRenderer.draw(it, r, data, before) }.out
        if (r.level == 3) assertEquals("letter $id of $number", o, now)
        else { assertEquals(o.lines().first(), now.lines().first()); assertEquals("letter $id of $number", withTheSentenceOf772(words(o), r.level), words(now)) }
    }
}

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class Migrate771DatabaseTest {
    @Test fun everyRowStays() {
        val f = of771("of771.db"); val before = open(f) { assertEquals(44, it.version); plain(it) }
        assertEquals(24, before.getValue("reminders").size); assertEquals(17, before.getValue("invoices").size); assertEquals(listOf("1", "2", "3"), before.getValue("reminders").map { it["level"] }.distinct().sortedBy { it })
        AppDatabase.tryOpen(app, f.name) // Room compares the result with the schema it expects.
        val once = open(f) { assertEquals(45, it.version); plain(it) }; sameAsBefore(before, once)
        repeat(2) { AppDatabase.tryOpen(app, f.name) }; assertEquals("opened again and again", once, open(f) { assertEquals(45, it.version); plain(it) })
    }

    /** 100,000 letters with values of every size: each is still there. */
    @Test fun aVeryFullTable() {
        val f = of771("full771.db"); val columns = "id, invoiceId, level, date, deadline, fee, openAmount"; val many = 100_000
        open(f) { db -> db.beginTransaction()
            db.compileStatement("INSERT INTO reminders ($columns) VALUES (?, ?, ?, ?, ?, ?, ?)").use { s -> for (n in 1..many) { s.bindLong(1, 1_000L + n); s.bindLong(2, 1L + n % 17); s.bindLong(3, 1L + n % 3); s.bindLong(4, 20_000L + n % 900); s.bindLong(5, 20_010L + n % 900); s.bindDouble(6, n % 7 * 2.5); s.bindDouble(7, n / 100.0); s.executeInsert() } }
            db.setTransactionSuccessful(); db.endTransaction() }
        fun sum(): String = open(f) { db -> val d = java.security.MessageDigest.getInstance("SHA-256"); db.rawQuery("SELECT $columns FROM reminders ORDER BY id", null).use { c -> assertEquals(many + 24, c.count); while (c.moveToNext()) d.update((0 until 7).joinToString("|") { c.getString(it) }.toByteArray()) }; d.digest().joinToString("") { "%02x".format(it) } }
        val before = sum(); val began = System.nanoTime(); AppDatabase.tryOpen(app, f.name); println("ZZ $many letters, migrated in ${(System.nanoTime() - began) / 1_000_000} ms")
        assertEquals(before, sum()); open(f) { db -> db.rawQuery("SELECT COUNT(*) FROM reminders WHERE firstInstallment IS NULL AND laterAmount = 0", null).use { it.moveToFirst(); assertEquals(many + 24, it.getInt(0)) } }
    }
}

/** A backup of 771 read into today's Kontor, on top of other data: rows, files, letters, and going on from there. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34]) @GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Restore771(private val name: String, private val password: String?) {
    @Test fun everythingComesBack() = runBlocking<Unit> {
        val before = open(of771("before.db"), ::plain); de.chc.rechnung.guide.GuideSeed.base(app)
        if (password != null) assertEquals(BackupService.Inspection.NeedsPassword, BackupService.inspect(app, file(name), null))
        val backup = opened(app, file(name), password); assertEquals(44, backup.manifest.dbVersion); assertEquals("0.9.55", backup.manifest.appVersion.substringBefore('-')); assertTrue(BackupService.isCompatible(app, backup.manifest))
        BackupService.restore(app, backup)
        app.database.openHelper.writableDatabase.version; sameAsBefore(before, open(app.getDatabasePath(BackupService.DB_NAME), ::plain), but = "device_info") // The name of a device stays with the device.
        assertEquals(300, File(app.filesDir, "belege/TEST-771.jpg").length()); lettersAsBefore()

        // The next letter of each invoice: one payment goes on by its stages, instalments by the oldest open one.
        val day = LocalDate.of(2027, 1, 20); val db = app.database; val said = HomeSummary.compute(app, day).overdue.associate { it.id to it.detail }
        val next = db.invoiceDao().getAll().filter { it.status == InvoiceStatus.FINALIZED }.sortedBy { it.id }.map { i ->
            val r = runCatching { Reminders.create(app, i.id, day, 10, 0.0) }; "${i.invoiceNumber} " + r.fold({ "${it.level} ${it.openAmount} ${it.firstInstallment} ${it.laterAmount}" }, { it.message!! }) + (said[i.id]?.let { " | " + it.substringAfterLast(" · ") } ?: "") }
        assertEquals(NEXT.trim(), next.joinToString("\n")); lettersAsBefore()
    }
}
/** Number, stage, amount asked for, oldest open instalment, what follows by plan | what the start page announces. Worked out by hand. */
private const val NEXT = """
2026-001 1 330.0 null 0.0 | Zahlungserinnerung fällig
2026-002 2 330.0 null 0.0 | 1. Mahnung fällig
2026-003 3 330.0 null 0.0 | 2. Mahnung fällig
2026-004 Es wurden bereits alle drei Stufen verschickt. | alle Mahnstufen verschickt
2026-005 Die Rechnung ist bereits bezahlt.
2026-006 3 230.0 null 0.0 | 2. Mahnung fällig
2026-007 1 330.0 1 0.0 | Zahlungserinnerung fällig
2026-008 2 330.0 1 0.0 | 1. Mahnung fällig
2026-009 3 330.0 1 0.0 | 2. Mahnung fällig
2026-010 Es wurden bereits alle drei Stufen verschickt. | alle Mahnstufen verschickt
2026-011 2 220.0 2 0.0 | 1. Mahnung fällig
2026-012 2 283.33 1 0.0 | 1. Mahnung fällig
2026-013 1 1000.0 1 0.0 | Zahlungserinnerung fällig
2026-014 3 132.0 1 198.0 | 2. Mahnung fällig
2026-015 2 220.0 1 110.0 | 1. Mahnung fällig
"""
class RestoreOpen771Test : Restore771("offen.zip", null)
class RestoreLocked771Test : Restore771("geschuetzt.rabk", "TEST-Passwort")
