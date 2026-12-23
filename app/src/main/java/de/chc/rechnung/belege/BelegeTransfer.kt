package de.chc.rechnung.belege

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Moving Belege data between Kontor and the separate Belege app (design §8). Shared by both apps: the part is written
 * from one app's database and files and read into the other's. Rows keep their ids, so corrections, split lines and
 * booked bank lines stay linked.
 *
 * Part = ZIP: `part.json` (format, summary, every row of [BelegeBackupPart.TABLES] as column → value) and
 * `files/<name>` for each file in the Belege folder. Generic over columns, so both apps' identical entities match and a
 * newer column on one side is simply skipped on the other.
 */
object BelegeTransfer {
    const val FORMAT = 1

    /** What a part (or a database) holds: rows per table, gross total of the receipts, number of files. */
    data class Summary(val counts: Map<String, Int>, val grossCents: Long, val files: Int) {
        val receipts get() = counts["expenses"] ?: 0
        val statements get() = counts["bank_statements"] ?: 0
        val isEmpty get() = counts.values.all { it == 0 } && files == 0

        fun toJson() = JSONObject().apply {
            put("counts", JSONObject(counts as Map<*, *>)); put("grossCents", grossCents); put("files", files)
        }

        companion object {
            fun fromJson(o: JSONObject): Summary {
                val c = o.getJSONObject("counts")
                return Summary(c.keys().asSequence().associateWith { c.getInt(it) }, o.getLong("grossCents"), o.getInt("files"))
            }
        }
    }

    class Mismatch(val expected: Summary, val actual: Summary) : Exception("Übernahme unvollständig")

    /** The part comes from another take-over than expected (e.g. a reinstalled Belege app) – nothing was written. */
    class NotPaired(val tookOverAt: Long) : Exception("Belege-Stand gehört nicht zu dieser Übernahme")

    fun summary(db: SupportSQLiteDatabase, filesDir: File): Summary {
        val counts = BelegeBackupPart.TABLES.associateWith { t -> db.query("SELECT COUNT(*) FROM $t").use { if (it.moveToFirst()) it.getInt(0) else 0 } }
        val gross = db.query("SELECT COALESCE(SUM(ROUND(gross * 100)), 0) FROM expenses").use { if (it.moveToFirst()) it.getLong(0) else 0L }
        return Summary(counts, gross, belegeFiles(filesDir).size)
    }

    private fun belegeFiles(filesDir: File): List<File> =
        File(filesDir, BelegeBackupPart.FILES_DIR).listFiles()?.filter { it.isFile }?.sortedBy { it.name } ?: emptyList()

    /**
     * Writes the whole Belege part of [db] and [filesDir] to [out] (closes it). [tookOverAt]: the Belege app's record of
     * which take-over its data comes from (Kontor's confirm time; 0 when Kontor writes).
     */
    fun write(db: SupportSQLiteDatabase, filesDir: File, out: OutputStream, tookOverAt: Long = 0L): Summary {
        val summary = summary(db, filesDir)
        val tables = JSONObject()
        for (t in BelegeBackupPart.TABLES) {
            val rows = JSONArray()
            db.query("SELECT * FROM $t").use { c -> while (c.moveToNext()) rows.put(row(c)) }
            tables.put(t, rows)
        }
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("part.json"))
            zip.write(JSONObject().put("format", FORMAT).put("tookOverAt", tookOverAt).put("summary", summary.toJson()).put("tables", tables).toString().toByteArray())
            zip.closeEntry()
            for (f in belegeFiles(filesDir)) {
                zip.putNextEntry(ZipEntry("files/" + f.name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return summary
    }

    private fun row(c: Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i)
            when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                Cursor.FIELD_TYPE_BLOB -> o.put(name, JSONObject().put("b64", Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP)))
                else -> o.put(name, c.getString(i))
            }
        }
        return o
    }

    /**
     * Reads a part into [db] and [filesDir]: rows replace rows with the same id, files are written into the Belege
     * folder. All rows in one transaction. Afterwards the target must hold at least what the part says (counts per
     * table, gross total, files) – otherwise [Mismatch] and the caller does not confirm the move.
     */
    fun read(
        db: SupportSQLiteDatabase, filesDir: File, input: InputStream, replace: Boolean = false,
        accept: (tookOverAt: Long) -> Boolean = { true },
    ): Summary {
        var part: JSONObject? = null
        // Files are staged on disk (many receipt photos would not fit in memory) and moved in after the checks.
        val staging = File(filesDir, BelegeBackupPart.FILES_DIR + "-incoming").apply { deleteRecursively(); mkdirs() }
        val dir = File(filesDir, BelegeBackupPart.FILES_DIR).apply { mkdirs() }
        val incoming = mutableSetOf<String>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                when {
                    e.name == "part.json" -> part = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    e.name.startsWith("files/") && !e.isDirectory -> {
                        val name = File(e.name).name // no paths from outside
                        if (name.isNotBlank()) File(staging, name).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        }
        val p = part ?: run { staging.deleteRecursively(); throw IllegalArgumentException("Keine Belege-Daten im Paket") }
        if (p.getInt("format") > FORMAT) { staging.deleteRecursively(); throw IllegalArgumentException("Bitte aktualisieren Sie die App, um diese Belege zu übernehmen.") }
        val tookOverAt = p.optLong("tookOverAt", 0L)
        if (!accept(tookOverAt)) { staging.deleteRecursively(); throw NotPaired(tookOverAt) }
        // Files only after the checks above, so a refused part leaves the folder as it was.
        staging.listFiles()?.forEach { f ->
            val to = File(dir, f.name)
            if (!f.renameTo(to)) { f.copyTo(to, overwrite = true); f.delete() }
            incoming += f.name
        }
        staging.deleteRecursively()
        val expected = Summary.fromJson(p.getJSONObject("summary"))
        val tables = p.getJSONObject("tables")
        db.beginTransaction()
        try {
            // Keep the rows exactly as they were (rev, changedAt, changedBy): the stamp triggers are paused for the copy.
            val triggers = db.query("SELECT name, sql FROM sqlite_master WHERE type = 'trigger' AND tbl_name IN (" +
                BelegeBackupPart.TABLES.joinToString { "'$it'" } + ")").use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) } }
            triggers.forEach { (name, _) -> db.execSQL("DROP TRIGGER IF EXISTS `$name`") }
            // Mirror mode (Kontor's copy after the move): the target becomes exactly the part – deleted rows go too.
            if (replace) BelegeBackupPart.TABLES.forEach { db.execSQL("DELETE FROM $it") }
            for (t in BelegeBackupPart.TABLES) {
                val rows = tables.optJSONArray(t) ?: continue
                val columns = db.query("PRAGMA table_info($t)").use { c -> buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONObject(i)
                    val v = ContentValues()
                    for (k in r.keys()) {
                        if (k !in columns) continue
                        when (val x = r.get(k)) {
                            JSONObject.NULL -> v.putNull(k)
                            is Int -> v.put(k, x.toLong())
                            is Long -> v.put(k, x)
                            is Double -> v.put(k, x)
                            is JSONObject -> v.put(k, Base64.decode(x.getString("b64"), Base64.NO_WRAP))
                            else -> v.put(k, x.toString())
                        }
                    }
                    db.insert(t, SQLiteDatabase.CONFLICT_REPLACE, v)
                }
            }
            triggers.forEach { (_, sql) -> db.execSQL(sql) }
            // Checked inside the transaction: on a mismatch the rows are rolled back (files stay, they are only extra).
            val rows = summary(db, filesDir)
            val ok = if (replace) rows.counts == expected.counts && rows.grossCents == expected.grossCents else
                expected.counts.all { (t, n) -> (rows.counts[t] ?: 0) >= n } &&
                    (rows.grossCents == expected.grossCents || rows.receipts > expected.receipts)
            if (!ok || incoming.size < expected.files) throw Mismatch(expected, rows)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        // Mirror mode: files no longer in the Belege app go too (only after a checked copy).
        if (replace) dir.listFiles()?.filter { it.isFile && it.name !in incoming }?.forEach { it.delete() }
        return expected
    }
}

/** Method names and keys of the Belege hand-over over the App-Verbund (answered by Kontor's provider). */
object BelegeHandoverContract {
    /** Kontor: what Kontor holds and whether it was moved: [KEY_SUMMARY] (JSON), [KEY_MOVED_AT] (0 = not moved). */
    const val METHOD_INFO = "belege.handover.info"
    /** Kontor: the Belege app has imported and checked the part; Kontor keeps its copy read-only from now on. */
    const val METHOD_CONFIRM = "belege.handover.confirm"
    /** Path for ContentResolver.openInputStream on the owner's Verbund authority (Kontor before the move, the Belege app after it): the part as ZIP. */
    const val PATH_PART = "belege/handover.zip"
    /** Belege app: mark receipts as exported (level B) after Kontor wrote the tax-advisor ZIP: [KEY_IDS], [KEY_AT]. */
    const val METHOD_MARK_EXPORTED = "belege.markExported"
    /** Belege app: delete practice receipts (supplier starting with „TEST“) with their files, for Kontor's „Übungsdaten löschen“ (M #36). Answers [KEY_IDS] = count. */
    const val METHOD_DELETE_PRACTICE = "belege.deletePractice"
    const val KEY_IDS = "ids"
    const val KEY_AT = "at"
    const val KEY_SUMMARY = "summary"
    const val KEY_MOVED_AT = "movedAt"
}

/**
 * Bank matching in the Belege app (step 5): open invoices and payments stay in Kontor; the Belege app asks for them
 * over Kontor's Verbund provider (signature-protected). [de.chc.rechnung.domain.OpenInvoiceList.Entry] has the same
 * name and shape in both apps, so these helpers are shared.
 */
object KontorBankContract {
    /** Kontor: the open invoices as JSON ([KEY_JSON]). */
    const val METHOD_OPEN_INVOICES = "invoices.open"
    /**
     * Kontor: book one incoming payment: [KEY_INVOICE_ID], [KEY_AMOUNT], [KEY_DATE] (epoch day), [KEY_NOTE]; answers
     * [KEY_OK] or [KEY_ERROR]. 770: with [KEY_LINE_ID] Kontor books a bank line only once and marks it itself
     * ([KEY_LINE_MARKED]); an older Kontor ignores the id, then the Belege app marks the line.
     */
    const val METHOD_BOOK_PAYMENT = "payments.book"
    const val KEY_JSON = "json"
    const val KEY_INVOICE_ID = "invoiceId"
    const val KEY_AMOUNT = "amount"
    const val KEY_DATE = "date"
    const val KEY_NOTE = "note"
    const val KEY_LINE_ID = "bankLineId"
    const val KEY_LINE_MARKED = "bankLineMarked"
    const val KEY_OK = "ok"
    const val KEY_ERROR = "error"

    fun toJson(list: List<de.chc.rechnung.domain.OpenInvoiceList.Entry>): String = org.json.JSONArray().apply {
        list.forEach { put(org.json.JSONObject().put("id", it.invoiceId).put("number", it.number).put("customer", it.customerName).put("open", it.open)) }
    }.toString()

    fun fromJson(json: String?): List<de.chc.rechnung.domain.OpenInvoiceList.Entry> = runCatching {
        val a = org.json.JSONArray(json ?: return emptyList())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            de.chc.rechnung.domain.OpenInvoiceList.Entry(o.getLong("id"), o.getString("number"), o.getString("customer"), o.getDouble("open"))
        }
    }.getOrDefault(emptyList())
}

/**
 * The look (M #37): the Belege app looks like the user's Kontor – style, dark mode, font. Kontor answers [METHOD] with
 * one string per key in [CHOICES] (the same keys as `settingsRepository.uiChoice`); the Belege app copies them on resume.
 * Without Kontor the defaults apply (Nordlicht II, system dark mode, standard font).
 */
object KontorLookContract {
    const val METHOD = "ui.look"
    /** Key → default, exactly as Kontor's theme reads them. */
    val CHOICES: Map<String, String> get() = mapOf(
        de.chc.rechnung.ui.theme.StyleChoice.KEY to de.chc.rechnung.ui.theme.StyleChoice.DEFAULT,
        de.chc.rechnung.ui.theme.DarkChoice.KEY to de.chc.rechnung.ui.theme.DarkChoice.SYSTEM,
        de.chc.rechnung.ui.theme.FontChoice.KEY to de.chc.rechnung.ui.theme.FontChoice.STANDARD,
    )
}
