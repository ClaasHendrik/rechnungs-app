package de.chc.rechnung.zeiten

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Moving the Zeiten data between Kontor and the separate Zeiten app (S, same design as Z's BelegeTransfer, design §8).
 * Shared by both apps (the Zeiten app gets this file through syncKontorShared). Rows keep their ids, so time entries
 * stay linked to their project and to the invoice they were billed on.
 *
 * Part = ZIP with `part.json`: format, summary, the take-over it belongs to, and every row of [TABLES] as
 * column → value. Generic over columns: a newer column on one side is simply skipped on the other.
 */
object ZeitenTransfer {
    const val FORMAT = 1
    /** Parents first (time_entries → projects). */
    val TABLES = listOf("projects", "time_entries")

    /** What a part (or a database) holds: rows per table and the total recorded minutes (the check sum). */
    data class Summary(val counts: Map<String, Int>, val minutes: Long) {
        val projects get() = counts["projects"] ?: 0
        val entries get() = counts["time_entries"] ?: 0
        val isEmpty get() = counts.values.all { it == 0 }

        fun toJson() = JSONObject().put("counts", JSONObject(counts as Map<*, *>)).put("minutes", minutes)

        companion object {
            fun fromJson(o: JSONObject): Summary {
                val c = o.getJSONObject("counts")
                return Summary(c.keys().asSequence().associateWith { c.getInt(it) }, o.getLong("minutes"))
            }
        }
    }

    class Mismatch(val expected: Summary, val actual: Summary) : Exception("Übernahme unvollständig")

    /** The part comes from another take-over than expected (e.g. a reinstalled Zeiten app) – nothing was written. */
    class NotPaired(val tookOverAt: Long) : Exception("Zeiten-Stand gehört nicht zu dieser Übernahme")

    fun summary(db: SupportSQLiteDatabase): Summary {
        val counts = TABLES.associateWith { t -> db.query("SELECT COUNT(*) FROM $t").use { if (it.moveToFirst()) it.getInt(0) else 0 } }
        val minutes = db.query("SELECT COALESCE(SUM(minutes), 0) FROM time_entries").use { if (it.moveToFirst()) it.getLong(0) else 0L }
        return Summary(counts, minutes)
    }

    /** Writes the whole Zeiten part of [db] to [out] (closes it). [tookOverAt]: Kontor's confirm time this data comes from (0 when Kontor writes). */
    fun write(db: SupportSQLiteDatabase, out: OutputStream, tookOverAt: Long = 0L): Summary {
        val summary = summary(db)
        val tables = JSONObject()
        for (t in TABLES) {
            val rows = JSONArray()
            db.query("SELECT * FROM $t").use { c -> while (c.moveToNext()) rows.put(row(c)) }
            tables.put(t, rows)
        }
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("part.json"))
            zip.write(JSONObject().put("format", FORMAT).put("tookOverAt", tookOverAt).put("summary", summary.toJson()).put("tables", tables).toString().toByteArray())
            zip.closeEntry()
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
                else -> o.put(name, c.getString(i))
            }
        }
        return o
    }

    /**
     * Reads a part into [db], all rows in one transaction; rows replace rows with the same id. [replace] = mirror mode
     * (Kontor's copy after the move): the target becomes exactly the part. Afterwards the counts and minutes must match
     * (at least, without [replace]) – otherwise [Mismatch], rolled back, and the caller does not confirm.
     */
    fun read(db: SupportSQLiteDatabase, input: InputStream, replace: Boolean = false, accept: (tookOverAt: Long) -> Boolean = { true }): Summary {
        var part: JSONObject? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "part.json") part = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
            }
        }
        val p = part ?: throw IllegalArgumentException("Keine Zeiten-Daten im Paket")
        if (p.getInt("format") > FORMAT) throw IllegalArgumentException("Bitte aktualisieren Sie die App, um diese Zeiten zu übernehmen.")
        val tookOverAt = p.optLong("tookOverAt", 0L)
        if (!accept(tookOverAt)) throw NotPaired(tookOverAt)
        val expected = Summary.fromJson(p.getJSONObject("summary"))
        val tables = p.getJSONObject("tables")
        db.beginTransaction()
        try {
            if (replace) TABLES.reversed().forEach { db.execSQL("DELETE FROM $it") }
            for (t in TABLES) {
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
                            else -> v.put(k, x.toString())
                        }
                    }
                    db.insert(t, SQLiteDatabase.CONFLICT_REPLACE, v)
                }
            }
            val rows = summary(db)
            val ok = if (replace) rows == expected else
                expected.counts.all { (t, n) -> (rows.counts[t] ?: 0) >= n } && (rows.minutes == expected.minutes || rows.entries > expected.entries)
            if (!ok) throw Mismatch(expected, rows)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return expected
    }
}

/** Method names and keys of the Zeiten hand-over over the App-Verbund. */
object ZeitenHandoverContract {
    /** Kontor: what Kontor holds and whether it was moved: [KEY_SUMMARY] (JSON), [KEY_MOVED_AT] (0 = not moved). */
    const val METHOD_INFO = "zeiten.handover.info"
    /** Kontor: the Zeiten app has imported and checked the part; Kontor keeps its copy read-only from now on. */
    const val METHOD_CONFIRM = "zeiten.handover.confirm"
    /** Path on the owner's Verbund authority (Kontor before the move, the Zeiten app after it): the part as ZIP. */
    const val PATH_PART = "zeiten/handover.zip"
    const val KEY_SUMMARY = "summary"
    const val KEY_MOVED_AT = "movedAt"
}
