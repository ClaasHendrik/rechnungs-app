package de.chc.rechnung.verbund

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Kontor's side of the Belege app (Z, 19.12.; contract [C]). Belege's data lives in Kontor's database: every DAO call
 * of the Belege app runs here on Kontor's own DAOs. Never throws across the process boundary: errors answer
 * {"error": German message}.
 */
object KontorBelegeHandlers {
    val METHODS = setOf(C.DAO, C.ADD_FILE, C.FILE, C.HANDBACK)

    private fun ok(v: Any?) = bundle(JSONObject().put("ok", v ?: JSONObject.NULL).toString())
    private fun error(msg: String) = bundle(JSONObject().put("error", msg).toString())
    private fun bundle(json: String) = Bundle().apply { putString(C.KEY_JSON, json) }

    /** A plain file name inside filesDir/belege – no paths. */
    private fun safeName(n: String?): String? = n?.trim()?.takeIf { it.isNotEmpty() && '/' !in it && '\\' !in it && it != "." && it != ".." }

    fun call(app: RechnungApp, method: String, arg: String?, extras: Bundle?): Bundle? = runBlocking {
        if (method !in METHODS) return@runBlocking null
        try {
            when (method) {
                C.DAO -> dao(app, JSONObject(arg ?: "{}"))
                C.ADD_FILE -> {
                    val name = safeName(arg) ?: return@runBlocking error("Der Dateiname fehlt.")
                    val pfd = extras?.getParcelable<ParcelFileDescriptor>(C.KEY_FILE) ?: return@runBlocking error("Die Datei fehlt.")
                    val bytes = pfd.use { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> s.readBytes() } }
                    ok(store(app, name, bytes))
                }
                C.FILE -> {
                    val name = safeName(arg) ?: return@runBlocking error("Der Dateiname fehlt.")
                    val f = File(de.chc.rechnung.belege.BelegeDaoCalls.filesDir(app), name)
                    if (!f.isFile) return@runBlocking error("Die Datei „$name“ gibt es in Kontor nicht.")
                    Bundle().apply { putParcelable(C.KEY_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) }
                }
                C.HANDBACK -> ok(handback(app, JSONObject(arg ?: "{}")))
                else -> null
            }
        } catch (e: Exception) {
            error(e.message?.takeIf { it.isNotBlank() && e is IllegalArgumentException } ?: "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal.")
        }
    }

    /** Same name and same bytes → nothing to do; name taken by other bytes → a new name. Returns the stored name. */
    internal fun store(app: RechnungApp, name: String, bytes: ByteArray): String {
        val dir = de.chc.rechnung.belege.BelegeDaoCalls.filesDir(app)
        var target = File(dir, name)
        if (target.isFile && target.readBytes().contentEquals(bytes)) return target.name
        var n = 1
        while (target.exists()) target = File(dir, name.substringBeforeLast('.') + "-$n" + (name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" })).also { n++ }
        target.writeBytes(bytes)
        return target.name
    }

    private suspend fun dao(app: RechnungApp, r: JSONObject): Bundle {
        val db = app.database
        return bundle(de.chc.rechnung.belege.BelegeDaoCalls.run(db.expenseDao(), db.bankStatementDao(), db.expenseLineDao(), db.bankLineDao(), db.bankCsvMappingDao(), r).toString())
    }

    private suspend fun handback(app: RechnungApp, r: JSONObject): JSONObject {
        val batchId = r.optString("batchId").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Die Übergabe ist unvollständig.")
        val db = app.database
        if (r.optString("mode") == "moved") return movedBack(app, batchId, r.optLong("tookOverAt"))
        val result = Handback.once(db, de.chc.verbund.VerbundChanges.BELEGE, batchId) {
            val idMap = HashMap<Long, Long>()
            var gross = BigDecimal.ZERO
            val expenses = J.list(r.optJSONArray("expenses"), J::expense)
            for (x in expenses) {
                idMap[x.id] = db.expenseDao().upsert(x.copy(id = 0, rev = 0, changedAt = 0, changedBy = ""))
                gross = gross.add(BigDecimal.valueOf(x.gross))
            }
            fun mapped(old: Long) = idMap[old] ?: throw IllegalArgumentException("Die Übergabe ist unvollständig (Beleg $old fehlt).")
            val corrections = J.list(r.optJSONArray("corrections"), J::correction)
            corrections.forEach { db.expenseDao().insertCorrection(it.copy(id = 0, expenseId = mapped(it.expenseId))) }
            val lines = J.list(r.optJSONArray("lines"), J::line)
            if (lines.isNotEmpty()) db.expenseLineDao().insertAll(lines.map { it.copy(id = 0, expenseId = mapped(it.expenseId)) })
            val statements = J.list(r.optJSONArray("statements"), J::statement)
            statements.forEach { db.bankStatementDao().upsert(it.copy(id = 0)) }
            var bankIn = 0; var bankSkipped = 0
            J.list(r.optJSONArray("bankLines"), J::bankLine).forEach { if (db.bankLineDao().insert(it.copy(id = 0)) == -1L) bankSkipped++ else bankIn++ }
            val mappings = J.list(r.optJSONArray("mappings"), J::mapping)
            mappings.forEach { db.bankCsvMappingDao().put(it) }
            JSONObject().apply {
                put("expenses", expenses.size); put("gross", gross.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("corrections", corrections.size); put("lines", lines.size); put("statements", statements.size)
                put("bankLines", bankIn); put("bankLinesSkipped", bankSkipped); put("mappings", mappings.size)
            }.toString()
        }
        return JSONObject(result)
    }

    /**
     * The Belege app's data came from Kontor (earlier take-over; Kontor kept a read-only copy). Kontor refreshes its
     * copy from that app one last time (same pairing rule as the mirror), makes its Belege normal again and answers
     * its whole Belege summary for the app to compare. Done once per batch id.
     */
    private suspend fun movedBack(app: RechnungApp, batchId: String, tookOverAt: Long): JSONObject {
        val db = app.database
        db.handbackDao().get(batchId)?.let { return JSONObject(it.resultJson) }
        if (tookOverAt == 0L || BelegeMoved.movedAt(app) != tookOverAt)
            throw IllegalArgumentException("Diese Belege gehören zu einer anderen Kontor-Installation. Bitte wenden Sie sich an den Support.")
        if (!BelegeMirror.refresh(app)) throw IllegalArgumentException("Kontor konnte die Belege nicht lesen. Bitte versuchen Sie es noch einmal.")
        val summary = de.chc.rechnung.belege.BelegeTransfer.summary(db.openHelper.writableDatabase, app.filesDir).toJson().toString()
        db.handbackDao().insert(HandbackBatch(batchId, de.chc.verbund.VerbundChanges.BELEGE, summary, System.currentTimeMillis()))
        BelegeMoved.reset(app)
        ModuleChanges.notify(app, de.chc.verbund.VerbundChanges.BELEGE)
        return JSONObject(summary)
    }
}
