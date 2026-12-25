package de.chc.rechnung.verbund

import de.chc.rechnung.data.FileLimits
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.room.withTransaction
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
                C.DAO -> dao(app, JSONObject(arg ?: "{}"), extras)
                C.ADD_FILE -> {
                    val name = safeName(arg) ?: return@runBlocking error("Der Dateiname fehlt.")
                    val pfd = extras?.getParcelable<ParcelFileDescriptor>(C.KEY_FILE) ?: return@runBlocking error("Die Datei fehlt.")
                    val bytes = pfd.use { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> FileLimits.readCapped(s, FileLimits.ATTACHMENT) } }
                        ?: return@runBlocking error(FileLimits.tooLarge(FileLimits.ATTACHMENT))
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
            error(de.chc.rechnung.ui.components.ownReason(e) ?: "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal.")
        }
    }

    /** Same name and same bytes → nothing to do, also when it got a new name last time; name taken by other bytes → a new name. Returns the stored name. */
    internal fun store(app: RechnungApp, name: String, bytes: ByteArray): String {
        val dir = de.chc.rechnung.belege.BelegeDaoCalls.filesDir(app)
        var target = File(dir, name)
        fun same() = target.isFile && target.length() == bytes.size.toLong() && target.readBytes().contentEquals(bytes)
        var n = 1
        while (target.exists() && !same()) target = File(dir, name.substringBeforeLast('.') + "-$n" + (name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" })).also { n++ }
        if (!target.exists()) target.writeBytes(bytes)
        return target.name
    }

    private val CREATING = setOf(C.EXPENSE_UPSERT, C.EXPENSE_SAVE, C.STATEMENT_UPSERT, C.BANK_INSERT)

    private suspend fun dao(app: RechnungApp, r: JSONObject, extras: Bundle?): Bundle {
        val db = app.database
        de.chc.verbund.VerbundPaging.request(extras)?.let { page -> de.chc.rechnung.belege.BelegeDaoCalls.page(db.belegePageDao(), r, page)?.let { return it } }
        var unused = emptySet<String>()
        val op = r.optString("op")
        val answer = RequestKeys.once(db, extras?.getString(de.chc.verbund.PendingRequests.EXTRA),
            // A payment that was already there answers -1 and names no record.
            made = { if (op in CREATING && r.getJSONObject("row").optLong("id") == 0L) listOf(it.getLong("ok")) else emptyList() },
            exists = {
                when (op) {
                    C.BANK_INSERT -> db.bankLineDao().getById(it) != null
                    C.STATEMENT_UPSERT -> db.bankStatementDao().getById(it) != null
                    else -> db.expenseDao().getById(it) != null
                }
            }) {
            db.withTransaction {
                val before = filesTouched(app, r)
                val answer = de.chc.rechnung.belege.BelegeDaoCalls.run(db.expenseDao(), db.bankStatementDao(), db.expenseLineDao(), db.bankLineDao(), db.bankCsvMappingDao(), r) { db.outgoingDao().linksOfPayment(it).isNotEmpty() }
                if (answer.has("ok") && before.isNotEmpty()) unused = before - filesUsed(app)
                answer.toString()
            }
        }
        // 770: a deleted or replaced receipt takes its photo along (after the change is stored).
        unused.forEach { name -> safeName(name)?.let { File(de.chc.rechnung.belege.BelegeDaoCalls.filesDir(app), it).delete() } }
        return bundle(answer)
    }

    /** The files a call may leave behind. */
    private suspend fun filesTouched(app: RechnungApp, r: JSONObject): Set<String> {
        val db = app.database
        return when (r.optString("op")) {
            C.EXPENSE_DELETE -> setOfNotNull(db.expenseDao().getById(r.optLong("id"))?.fileName)
            C.EXPENSE_UPSERT, C.EXPENSE_SAVE -> setOfNotNull(db.expenseDao().getById(r.getJSONObject("row").optLong("id"))?.fileName)
            C.STATEMENT_DELETE -> setOfNotNull(db.bankStatementDao().getById(r.optLong("id"))?.fileName)
            C.STATEMENT_UPSERT -> setOfNotNull(db.bankStatementDao().getById(r.getJSONObject("row").optLong("id"))?.fileName)
            C.CORRECTIONS_DELETE -> db.expenseDao().corrections(r.optLong("expenseId")).filter { it.field == "fileName" }.map { it.oldValue }.toSet()
            else -> emptySet()
        }
    }

    /** Every file a row still names, the kept originals of corrected receipts included. */
    private suspend fun filesUsed(app: RechnungApp): Set<String> {
        val db = app.database
        return buildSet {
            db.expenseDao().getAll().forEach { e -> e.fileName?.let(::add) }
            db.bankStatementDao().getAll().forEach { add(it.fileName) }
            db.expenseDao().allCorrections().filter { it.field == "fileName" }.forEach { add(it.oldValue); add(it.newValue) }
        }
    }

    private suspend fun handback(app: RechnungApp, r: JSONObject): JSONObject {
        val batchId = r.optString("batchId").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Die Übergabe ist unvollständig.")
        val db = app.database
        if (r.optString("mode") == "moved") return movedBack(app, Handback.Sent(batchId, r), r.optLong("tookOverAt"))
        val result = Handback.once(db, de.chc.verbund.VerbundChanges.BELEGE, Handback.Sent(batchId, r)) {
            val idMap = HashMap<Long, Long>()
            var gross = BigDecimal.ZERO
            val expenses = J.list(r.optJSONArray("expenses"), J::expense)
            val corrections = J.list(r.optJSONArray("corrections"), J::correction)
            val lines = J.list(r.optJSONArray("lines"), J::line)
            // A take-over whose answer got lost leaves a copy in the Belege app: the same id and creation time is the
            // same receipt, never a second one. The version changed last wins.
            val kept = HashSet<Long>()
            // 770: only rows Kontor had before this import can be "the same" – never one this import has just numbered.
            val own = db.expenseDao().getAll().associateBy { it.id }
            val ownStatements = db.bankStatementDao().getAll().associateBy { it.id }
            for (x in expenses) {
                gross = gross.add(BigDecimal.valueOf(x.gross))
                val mine = own[x.id]?.takeIf { it.createdAt == x.createdAt }
                if (mine == null) {
                    idMap[x.id] = db.expenseDao().upsert(x.copy(id = 0, rev = 0, changedAt = 0, changedBy = ""))
                    continue
                }
                idMap[x.id] = mine.id
                if (x.changedAt > mine.changedAt) {
                    db.expenseDao().upsert(x.copy(id = mine.id, rev = mine.rev, changedAt = mine.changedAt,
                        changedBy = mine.changedBy, exportedAt = mine.exportedAt ?: x.exportedAt))
                    db.expenseLineDao().deleteFor(mine.id)
                } else kept += mine.id
            }
            fun mapped(old: Long) = idMap[old] ?: throw IllegalArgumentException("Die Übergabe ist unvollständig (Beleg $old fehlt).")
            val known = idMap.values.flatMap { db.expenseDao().corrections(it) }
                .map { listOf(it.expenseId, it.field, it.oldValue, it.newValue, it.at) }.toHashSet()
            corrections.forEach {
                val c = it.copy(id = 0, expenseId = mapped(it.expenseId))
                if (listOf(c.expenseId, c.field, c.oldValue, c.newValue, c.at) !in known) db.expenseDao().insertCorrection(c)
            }
            val newLines = lines.map { it.copy(id = 0, expenseId = mapped(it.expenseId)) }.filter { it.expenseId !in kept }
            if (newLines.isNotEmpty()) db.expenseLineDao().insertAll(newLines)
            val statements = J.list(r.optJSONArray("statements"), J::statement)
            val statementIds = statements.map {
                ownStatements[it.id]?.takeIf { mine -> mine.addedAt == it.addedAt }?.id ?: db.bankStatementDao().upsert(it.copy(id = 0))
            }
            var bankIn = 0; var bankSkipped = 0
            val there = db.bankLineDao().getAll().associateBy { it.dedupeKey }
            J.list(r.optJSONArray("bankLines"), J::bankLine).forEach {
                if (db.bankLineDao().insert(it.copy(id = 0)) != -1L) bankIn++ else {
                    bankSkipped++
                    // Kontor has the line already: a booking made in the Belege app is kept, if Kontor's is still open.
                    val mine = there[it.dedupeKey]
                    if (mine != null && mine.status == "NEW" && it.status == "BOOKED")
                        db.bankLineDao().setStatus(mine.id, it.status, it.invoiceId)
                }
            }
            val mappings = J.list(r.optJSONArray("mappings"), J::mapping)
            mappings.forEach { db.bankCsvMappingDao().put(it) }
            val stored = idMap.values.toSet().filter { db.expenseDao().getById(it) != null }
            Handback.complete(stored.size, expenses.size)
            Handback.complete(statementIds.toSet().count { db.bankStatementDao().getById(it) != null }, statements.size)
            val logged = stored.flatMap { db.expenseDao().corrections(it) }
                .map { listOf(it.expenseId, it.field, it.oldValue, it.newValue, it.at) }.toHashSet()
            Handback.complete(corrections.count { listOf(mapped(it.expenseId), it.field, it.oldValue, it.newValue, it.at) in logged }, corrections.size)
            val written = stored.filter { it !in kept }
            if (written.isNotEmpty()) Handback.complete(db.expenseLineDao().forExpenses(written).size, newLines.size)
            JSONObject().apply {
                put("expenses", stored.size); put("gross", gross.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("corrections", corrections.size); put("lines", lines.size); put("statements", statements.size)
                put("bankLines", bankIn); put("bankLinesSkipped", bankSkipped); put("mappings", mappings.size)
            }.toString()
        }
        // Everything is in Kontor now, so its Belege must not stay read-only (lost take-over answer).
        free(app)
        return JSONObject(result)
    }

    private fun free(app: RechnungApp) {
        if (BelegeMoved.movedAt(app) == 0L) return
        BelegeMoved.reset(app)
        ModuleChanges.notify(app, de.chc.verbund.VerbundChanges.BELEGE)
    }

    /**
     * The Belege app's data came from Kontor (earlier take-over; Kontor kept a read-only copy). Kontor refreshes its
     * copy from that app one last time (same pairing rule as the mirror), makes its Belege normal again and answers
     * its whole Belege summary for the app to compare. Done once per batch id.
     */
    private suspend fun movedBack(app: RechnungApp, sent: Handback.Sent, tookOverAt: Long): JSONObject {
        val db = app.database
        Handback.known(db, sent)?.let {
            // Stopped after saving the batch: the retry still frees Kontor.
            if (BelegeMoved.movedAt(app) == tookOverAt) free(app)
            return JSONObject(it)
        }
        if (tookOverAt == 0L || BelegeMoved.movedAt(app) != tookOverAt)
            throw IllegalArgumentException("Diese Belege gehören zu einer anderen Kontor-Installation. Bitte wenden Sie sich an den Support.")
        if (!BelegeMirror.refresh(app)) throw IllegalArgumentException("Kontor konnte die Belege nicht lesen. Bitte versuchen Sie es noch einmal.")
        val summary = de.chc.rechnung.belege.BelegeTransfer.summary(db.openHelper.writableDatabase, app.filesDir).toJson().toString()
        db.withTransaction { Handback.keep(db, de.chc.verbund.VerbundChanges.BELEGE, sent, summary) }
        free(app)
        return JSONObject(summary)
    }
}
