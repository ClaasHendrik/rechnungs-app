package de.chc.verbund

import android.database.Cursor
import org.json.JSONObject
import java.util.UUID

/**
 * 772: what a hand-back of old own data („Daten an Kontor zurückgeben“) says about its contents. After a move the same data may
 * lie on two phones and be handed back by both, possibly in two versions. Kontor keeps both values with its answer:
 *  - [RECORDS]: which records these are (number and creation time), the same for every version of them;
 *  - [FINGERPRINT]: all their values.
 */
object HandbackContent {
    const val RECORDS = "records"
    const val FINGERPRINT = "fingerprint"

    /** Set by Kontor or the database itself, not by the user. */
    private val STAMPS = setOf("rev", "changedAt", "changedBy")

    /** [queries]: two columns each, the record's number (or key) and its creation time, in a fixed order. */
    fun records(module: String, queries: List<String>, query: (String) -> Cursor): String = hash(buildString {
        append(module)
        for (q in queries) { append('|'); query(q).use { c -> while (c.moveToNext()) append(c.getString(0)).append(':').append(c.getLong(1)).append(';') } }
    })

    /** Empty values are left out, so that a column added by a later version does not change it. */
    fun fingerprint(tables: List<String>, query: (String) -> Cursor): String = hash(buildString {
        for (t in tables) {
            append('|').append(t)
            query("SELECT * FROM $t").use { c -> buildList { while (c.moveToNext()) add(row(c)) } }.sorted().forEach { append(';').append(it) }
        }
    })

    private fun row(c: Cursor) = (0 until c.columnCount).filter { c.getColumnName(it) !in STAMPS }.mapNotNull { i ->
        val v = when (c.getType(i)) {
            Cursor.FIELD_TYPE_NULL -> ""
            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i).let { if (it == 0.0) "" else it.toString() }
            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i).let { if (it == 0L) "" else it.toString() }
            else -> c.getString(i)
        }
        v.takeIf { it.isNotEmpty() }?.let { c.getColumnName(i) + "=" + JSONObject.quote(it) }
    }.sorted().joinToString(",")

    private fun hash(s: String) = UUID.nameUUIDFromBytes(s.toByteArray()).toString()
}
