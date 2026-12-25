package de.chc.zeiten

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.KontorRefused
import de.chc.rechnung.zeiten.ZeitenJson as J
import de.chc.rechnung.zeiten.ZeitenTransfer
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.HandbackContent
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.util.UUID

/**
 * „Daten an Kontor zurückgeben“ (M #41.2, Claas 19.12.: all data in Kontor's database; same as Z's Belege hand-back).
 * Projects and hours this app still holds in its old own database go to Kontor in one call; the app compares Kontor's
 * counts and minutes with its own and only then empties its database. The batch id is kept until then, so a lost
 * answer is retried without importing twice. Two cases:
 *  - the data came from Kontor (earlier take-over): Kontor refreshes its read-only copy from this app one last time
 *    and makes it normal again ("moved");
 *  - the app was used on its own: rows are imported into Kontor with new ids ("rows").
 */
object KontorHandback {
    class Mismatch(message: String) : Exception(message)

    /** 771: counts finished hand-backs. The screen may be rebuilt while one runs; then only this tells it to look again. */
    val finished = kotlinx.coroutines.flow.MutableStateFlow(0)

    private const val PREFS = "kontor_handback"
    private const val KEY_BATCH = "batchId"
    private val RECORDS = listOf("SELECT id, createdAt FROM projects ORDER BY id", "SELECT id, createdAt FROM time_entries ORDER BY id")

    /** What is still here, or null if the old database is empty. */
    fun pending(context: Context): ZeitenTransfer.Summary? {
        val app = context.applicationContext as RechnungApp
        return ZeitenTransfer.summary(app.localDatabase.openHelper.readableDatabase).takeUnless { it.isEmpty }
    }

    /**
     * 772: number, records and values of this hand-back, see [HandbackContent]. Made from the data themselves: the old data may lie on
     * two phones after a move; whichever hands them back second, Kontor knows them. An older Kontor looks only at the number, so
     * another version gets another number: better there twice than lost. Once noted they stay (up to 771: a random number).
     */
    private fun JSONObject.withContent(context: Context): JSONObject {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val db = (context.applicationContext as RechnungApp).localDatabase.openHelper.readableDatabase
        val values = p.getString(HandbackContent.FINGERPRINT, null) ?: HandbackContent.fingerprint(ZeitenTransfer.TABLES) { db.query(it) }
        val records = HandbackContent.records("zeiten", RECORDS) { db.query(it) }
        val batch = p.getString(KEY_BATCH, null) ?: UUID.nameUUIDFromBytes("$records $values".toByteArray()).toString()
        p.edit().putString(KEY_BATCH, batch).putString(HandbackContent.FINGERPRINT, values).commit()
        return put(KEY_BATCH, batch).put(HandbackContent.RECORDS, records).put(HandbackContent.FINGERPRINT, values)
    }

    /** Hands everything over; throws [Mismatch] or [KontorRefused] (then nothing here is deleted). Returns the projects handed back. */
    fun run(context: Context): Int = runBlocking {
        val app = context.applicationContext as RechnungApp
        val local = pending(context) ?: return@runBlocking 0
        val tookOverAt = ZeitenHandover.tookOverAt(context)
        val req = JSONObject().withContent(context)
        if (tookOverAt > 0L) {
            req.put("mode", "moved").put("tookOverAt", tookOverAt)
        } else {
            val ldb = app.localDatabase
            req.put("mode", "rows")
                .put("projects", J.array(ldb.projectDao().getAll(), J::project))
                .put("entries", J.array(ldb.timeEntryDao().getAll(), J::entry))
        }
        val b = app.database.call(C.HANDBACK, req.toString(), null) ?: throw KontorRefused(C.NO_KONTOR)
        val o = JSONObject(C.json(b) ?: throw KontorRefused(C.NO_KONTOR))
        if (o.has("error")) throw KontorRefused(C.calm(o.optString("error"), "Kontor konnte die Daten gerade nicht übernehmen. Hier ist nichts gelöscht."))
        check(o.getJSONObject("ok"), local)
        // Everything arrived: empty the old database, forget the batch and the take-over.
        app.localDatabase.clearAllTables()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        ZeitenHandover.forget(context)
        finished.update { it + 1 }
        local.projects
    }

    private fun check(r: JSONObject, local: ZeitenTransfer.Summary) {
        val wrong = "Kontor hat nicht alles übernommen. Hier ist nichts gelöscht – bitte versuchen Sie es noch einmal."
        val ok = if (r.has("counts")) ZeitenTransfer.Summary.fromJson(r).let { k -> k.projects == local.projects && k.entries == local.entries && k.minutes == local.minutes }
        else r.getInt("projects") == local.projects && r.getInt("entries") == local.entries && r.getLong("minutes") == local.minutes
        if (!ok) throw Mismatch(wrong)
    }
}
