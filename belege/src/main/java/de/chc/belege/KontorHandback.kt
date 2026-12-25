package de.chc.belege

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.math.BigDecimal
import java.util.UUID

/**
 * „Daten an Kontor zurückgeben“ (M #55.2, Claas 19.12.: all data in Kontor's database). Receipts this app still holds
 * in its old own database go to Kontor in one call; the app compares Kontor's counts and total with its own and only
 * then empties its database. The batch id is kept until that point, so a lost answer is retried without importing
 * twice. Two cases:
 *  - the data came from Kontor (earlier take-over): Kontor refreshes its read-only copy from this app one last time
 *    and makes it normal again ("moved");
 *  - the app was used on its own: rows and files are imported into Kontor with new ids ("rows").
 */
object KontorHandback {
    class Mismatch(message: String) : Exception(message)

    /** 771: counts finished hand-backs. The screen may be rebuilt while one runs; then only this tells it to look again. */
    val finished = kotlinx.coroutines.flow.MutableStateFlow(0)

    private const val PREFS = "kontor_handback"
    private const val KEY_BATCH = "batchId"

    /** What is still here, or null if the old database is empty. */
    fun pending(context: Context): BelegeTransfer.Summary? {
        val app = context.applicationContext as RechnungApp
        val s = BelegeTransfer.summary(app.localDatabase.openHelper.readableDatabase, java.io.File(context.filesDir, "no-files"))
        return s.takeUnless { it.counts.values.all { n -> n == 0 } }
    }

    /**
     * 772: made from the records themselves (number and creation time). The old data may lie on two phones after a move; whichever
     * hands it back second, Kontor knows the batch and does not import it again. One already noted (up to 771: a random one) stays.
     */
    private fun batchId(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString(KEY_BATCH, null)?.let { return it }
        val app = context.applicationContext as RechnungApp
        val db = app.localDatabase.openHelper.readableDatabase
        val ids = StringBuilder()
        for (q in listOf("SELECT id, createdAt FROM expenses ORDER BY id", "SELECT id, addedAt FROM bank_statements ORDER BY id", "SELECT dedupeKey, 0 FROM bank_lines ORDER BY dedupeKey"))
            db.query(q).use { c -> while (c.moveToNext()) ids.append(c.getString(0)).append(':').append(c.getLong(1)).append(';'); ids.append('|') }
        return UUID.nameUUIDFromBytes(ids.toString().toByteArray()).toString().also { p.edit().putString(KEY_BATCH, it).commit() }
    }

    /** Hands everything over; throws [Mismatch] or [KontorRefused] (then nothing here is deleted). Returns the receipts handed back. */
    fun run(context: Context): Int = runBlocking {
        val app = context.applicationContext as RechnungApp
        val local = pending(context) ?: return@runBlocking 0
        val remote = app.database
        val tookOverAt = KontorHandover.tookOverAt(context)
        val req = JSONObject().put("batchId", batchId(context))
        if (tookOverAt > 0L) {
            req.put("mode", "moved").put("tookOverAt", tookOverAt)
        } else {
            val ldb = app.localDatabase
            val expenses = ldb.expenseDao().getAll().map { it.copy(fileName = remote.pushFile(it.fileName)) }
            val statements = ldb.bankStatementDao().getAll().map { it.copy(fileName = remote.pushFile(it.fileName) ?: it.fileName) }
            val ids = expenses.map { it.id }
            req.put("mode", "rows")
                .put("expenses", J.array(expenses, J::expense))
                .put("corrections", J.array(ldb.expenseDao().allCorrections(), J::correction))
                .put("lines", J.array(if (ids.isEmpty()) emptyList() else ldb.expenseLineDao().forExpenses(ids), J::line))
                .put("statements", J.array(statements, J::statement))
                .put("bankLines", J.array(ldb.bankLineDao().getAll(), J::bankLine))
                .put("mappings", J.array(allMappings(app), J::mapping))
        }
        val b = remote.call(C.HANDBACK, req.toString(), null) ?: throw KontorRefused(C.NO_KONTOR)
        val o = JSONObject(b.getString(C.KEY_JSON) ?: throw KontorRefused(C.NO_KONTOR))
        if (o.has("error")) throw KontorRefused(o.getString("error"))
        val r = o.getJSONObject("ok")
        check(r, local)
        // Everything arrived: empty the old database (the files stay as preview cache), forget the batch and the take-over.
        app.localDatabase.clearAllTables()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("kontor_handover", Context.MODE_PRIVATE).edit().clear().apply()
        finished.update { it + 1 }
        local.receipts
    }

    private suspend fun allMappings(app: RechnungApp) =
        app.localDatabase.openHelper.readableDatabase.query("SELECT signature, mapping, savedAt FROM bank_csv_mappings").use { c ->
            buildList { while (c.moveToNext()) add(de.chc.rechnung.belege.BankCsvMapping(c.getString(0), c.getString(1), c.getLong(2))) }
        }

    private fun check(r: JSONObject, local: BelegeTransfer.Summary) {
        val wrong = "Kontor hat nicht alles übernommen. Hier ist nichts gelöscht – bitte versuchen Sie es noch einmal."
        if (r.has("counts")) { // "moved": Kontor's whole Belege state after the refresh
            val k = BelegeTransfer.Summary.fromJson(r)
            if (k.counts != local.counts || k.grossCents != local.grossCents) throw Mismatch(wrong)
            return
        }
        val n = local.counts
        val grossCents = BigDecimal(r.getString("gross")).movePointRight(2).toLong()
        val ok = r.getInt("expenses") == (n["expenses"] ?: 0) && grossCents == local.grossCents &&
            r.getInt("corrections") == (n["expense_corrections"] ?: 0) && r.getInt("lines") == (n["expense_lines"] ?: 0) &&
            r.getInt("statements") == (n["bank_statements"] ?: 0) &&
            r.getInt("bankLines") + r.getInt("bankLinesSkipped") == (n["bank_lines"] ?: 0) && r.getInt("mappings") == (n["bank_csv_mappings"] ?: 0)
        if (!ok) throw Mismatch(wrong)
    }
}
