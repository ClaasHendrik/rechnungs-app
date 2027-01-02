package de.chc.belege

import android.content.Context
import android.os.Bundle
import android.os.ParcelFileDescriptor
import de.chc.rechnung.belege.BankCsvMapping
import de.chc.rechnung.belege.BankCsvMappingDao
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineDao
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.BankStatementDao
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.ExpenseDao
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.belege.ExpenseLineDao
import de.chc.rechnung.belege.ReceiptSave
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import de.chc.verbund.StrictReadsKey
import de.chc.verbund.PendingRequests
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundChanges
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** A Kontor answer the app shows as it is (German). */
class KontorRefused(message: String) : Exception(message)

/**
 * The Belege app's data, kept in Kontor's database (Claas 19.12.2026, M #55). Same DAO interfaces as the old own
 * database, so every shared screen stays as it is; each call goes to Kontor ([C.DAO]). Lists refresh whenever Kontor
 * reports a change ([VerbundChanges]). Receipt files are copied into Kontor on save and fetched into this app's
 * filesDir/belege when a row needs them (the shared preview code reads from there).
 */
class RemoteBelegeData(private val context: Context) {
    /** Test hook: the call into Kontor (Robolectric has no second app). */
    @Volatile var call: (String, String?, Bundle?) -> Bundle? = { method, arg, extras ->
        val pkg = kontorPackage() ?: throw KontorRefused(C.NO_KONTOR)
        Verbund.call(context, pkg, method, arg, extras)
    }
    @Volatile var kontorPackage: () -> String? = { Verbund.findSibling(context, Verbund.KONTOR_PACKAGES) }
    @Volatile var changes: () -> Flow<Unit> = {
        VerbundChanges.changes(context, kontorPackage() ?: Verbund.KONTOR_PACKAGES.first(), VerbundChanges.BELEGE)
    }

    private fun answer(b: Bundle?): Any? {
        val json = b?.getString(C.KEY_JSON) ?: throw KontorRefused(C.NO_KONTOR)
        val o = JSONObject(json)
        if (o.optBoolean(C.CHANGED)) throw Belege.ChangedMeanwhile()
        if (o.has("error")) throw KontorRefused(o.getString("error"))
        return if (o.isNull("ok")) null else o.get("ok")
    }

    private suspend fun dao(op: String, build: JSONObject.() -> Unit = {}): Any? = withContext(Dispatchers.IO) {
        answer(call(C.DAO, JSONObject().put("op", op).apply(build).toString(), null))
    }
    /** A call that creates a record: the same save after a lost answer does not make a second one ([PendingRequests]). */
    private suspend fun create(op: String, build: JSONObject.() -> Unit): Any? = withContext(Dispatchers.IO) {
        val arg = JSONObject().put("op", op).apply(build).toString()
        answer(PendingRequests.send(context, C.DAO + arg) { call(C.DAO, arg, it) })
    }
    // Reads never crash a screen: without Kontor (or on a refused read) they show nothing; the screen already says
    // „Kontor installieren“ then. Writes throw [KontorRefused] with the German text, the editors show it.
    private suspend fun <T> list(op: String, f: (JSONObject) -> T, build: JSONObject.() -> Unit = {}): List<T> =
        try { J.list(dao(op, build) as JSONArray?, f) } catch (e: KontorRefused) { unanswered(e); emptyList() }
    /** A long list in pages ([VerbundPaging]). A page without an answer fails the whole read: never a part as if all. */
    private suspend fun <T> paged(op: String, f: (JSONObject) -> T, order: Comparator<T>, build: JSONObject.() -> Unit = {}): List<T> =
        try {
            withContext(Dispatchers.IO) {
                val request = JSONObject().put("op", op).apply(build).toString()
                VerbundPaging.all(VerbundPaging.ROWS) { extras ->
                    val b = call(C.DAO, request, extras)
                    J.list(answer(b) as JSONArray?, f) to VerbundPaging.next(b!!)
                }.sortedWith(order)
            }
        } catch (e: KontorRefused) { unanswered(e); emptyList() }

    // Same order as Kontor's queries: pages come by id.
    private val receiptsOldestFirst = compareBy<Expense>({ it.date }, { it.id })
    private val receiptsNewestFirst = compareByDescending<Expense> { it.date }.thenByDescending { it.id }
    private val bankNewestFirst = compareByDescending<BankLine> { it.bookingDate }.thenByDescending { it.id }
    private val bankOldestFirst = compareBy<BankLine>({ it.bookingDate }, { it.id })

    private suspend fun <T> one(op: String, f: (JSONObject) -> T, build: JSONObject.() -> Unit = {}): T? =
        try { (dao(op, build) as JSONObject?)?.let(f) } catch (e: KontorRefused) { unanswered(e); null }
    /** 770: a failed read is said on screen; inside a save or delete it stops the action ([StrictReads]). */
    private suspend fun unanswered(e: KontorRefused) {
        if (kotlin.coroutines.coroutineContext[StrictReadsKey] != null) throw e
        KontorConnection.reportFailedRead()
    }
    private fun long(v: Any?) = (v as Number).toLong()

    private fun <T> live(load: suspend () -> List<T>): Flow<List<T>> =
        merge(changes(), KontorConnection.retries.drop(1).map { }).map { runCatching { load() }.getOrDefault(emptyList()) }.flowOn(Dispatchers.IO)

    // ---- files ----
    /** Copies a local receipt file into Kontor; returns the name Kontor stored it under. The local file then has that name, too. */
    suspend fun pushFile(name: String?): String? = copyFile(name).also { rename(name, it) }

    fun rename(name: String?, stored: String?) {
        if (name != null && stored != null && stored != name) File(Belege.dir(context), name).let { if (it.isFile) it.renameTo(File(it.parentFile, stored)) }
    }

    /** As [pushFile], but the local file keeps its name. */
    suspend fun copyFile(name: String?): String? = withContext(Dispatchers.IO) {
        if (name == null) return@withContext null
        val f = File(Belege.dir(context), name)
        if (!f.isFile) return@withContext name // already in Kontor (fetched earlier) or no file
        val extras = Bundle().apply { putParcelable(C.KEY_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) }
        (answer(call(C.ADD_FILE, name, extras)) as String)
    }

    /** Makes sure Kontor's file [name] is here for the preview. Never throws. */
    fun fetchFile(name: String?) {
        if (name == null) return
        val f = File(Belege.dir(context), name)
        if (f.isFile) return
        runCatching {
            val b = call(C.FILE, name, null) ?: return
            val pfd = b.getParcelable<ParcelFileDescriptor>(C.KEY_FILE) ?: return
            val tmp = File(f.parentFile, "$name.part")
            pfd.use { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> tmp.outputStream().use { o -> s.copyTo(o) } } }
            tmp.renameTo(f)
        }
    }
    private fun withFiles(es: List<Expense>) = es.onEach { fetchFile(it.fileName) }
    private fun withStatementFiles(ss: List<BankStatement>) = ss.onEach { fetchFile(it.fileName) }

    val expenses = object : ExpenseDao {
        override fun observeAll(): Flow<List<Expense>> = live { withFiles(paged(C.EXPENSES_ALL, J::expense, receiptsNewestFirst)) }
        override suspend fun getAll(): List<Expense> = paged(C.EXPENSES_ALL, J::expense, receiptsOldestFirst)
        override suspend fun getBetween(from: LocalDate, to: LocalDate): List<Expense> = paged(C.EXPENSES_BETWEEN, J::expense, receiptsOldestFirst) { put("from", from.toString()); put("to", to.toString()) }
        override suspend fun getById(id: Long): Expense? = one(C.EXPENSE_BY_ID, J::expense) { put("id", id) }?.also { withContext(Dispatchers.IO) { fetchFile(it.fileName) } }
        override suspend fun upsert(e: Expense): Long {
            val row = e.copy(fileName = pushFile(e.fileName))
            return long(if (e.id == 0L) create(C.EXPENSE_UPSERT) { put("row", J.expense(row)) } else dao(C.EXPENSE_UPSERT) { put("row", J.expense(row)) })
        }
        override suspend fun delete(id: Long) { dao(C.EXPENSE_DELETE) { put("id", id) } }
        override suspend fun markExported(ids: List<Long>, at: Long) { dao(C.EXPENSE_MARK_EXPORTED) { put("ids", JSONArray(ids)); put("at", at) } }
        override suspend fun markExportedBlock(ids: List<Long>, at: Long) = markExported(ids, at)
        override suspend fun corrections(expenseId: Long): List<ExpenseCorrection> = list(C.CORRECTIONS, J::correction) { put("expenseId", expenseId) }
        override suspend fun allCorrections(): List<ExpenseCorrection> = paged(C.CORRECTIONS_ALL, J::correction, compareBy<ExpenseCorrection>({ it.at }, { it.id }))
        override suspend fun insertCorrection(c: ExpenseCorrection): Long = long(dao(C.CORRECTION_INSERT) { put("row", J.correction(c)) })
        override suspend fun deleteCorrections(expenseId: Long) { dao(C.CORRECTIONS_DELETE) { put("expenseId", expenseId) } }
    }

    val statements = object : BankStatementDao {
        override fun observeAll(): Flow<List<BankStatement>> = live { withStatementFiles(paged(C.STATEMENTS_ALL, J::statement, compareByDescending<BankStatement> { it.year }.thenByDescending { it.month }.thenByDescending { it.id })) }
        override suspend fun getAll(): List<BankStatement> = paged(C.STATEMENTS_ALL, J::statement, compareBy<BankStatement>({ it.year }, { it.month }, { it.id }))
        override suspend fun getById(id: Long): BankStatement? = one(C.STATEMENT_BY_ID, J::statement) { put("id", id) }?.also { withContext(Dispatchers.IO) { fetchFile(it.fileName) } }
        override suspend fun upsert(s: BankStatement): Long {
            val row = s.copy(fileName = pushFile(s.fileName) ?: s.fileName)
            return long(if (s.id == 0L) create(C.STATEMENT_UPSERT) { put("row", J.statement(row)) } else dao(C.STATEMENT_UPSERT) { put("row", J.statement(row)) })
        }
        override suspend fun delete(id: Long) { dao(C.STATEMENT_DELETE) { put("id", id) } }
    }

    val lines = object : ExpenseLineDao {
        override suspend fun forExpense(expenseId: Long): List<ExpenseLine> = list(C.LINES_FOR, J::line) { put("expenseId", expenseId) }
        // Asked for in batches, so the answer stays small; one unanswered batch fails the whole read.
        override suspend fun forExpenses(ids: List<Long>): List<ExpenseLine> = try {
            ids.chunked(VerbundPaging.ROWS)
                .flatMap { batch -> J.list(dao(C.LINES_FOR_MANY) { put("ids", JSONArray(batch)) } as JSONArray?, J::line) }
                .sortedWith(compareBy<ExpenseLine>({ it.expenseId }, { it.id }))
        } catch (e: KontorRefused) { unanswered(e); emptyList() }
        override suspend fun forExpensesBlock(ids: List<Long>) = forExpenses(ids)
        override suspend fun insertAll(lines: List<ExpenseLine>) { dao(C.LINES_INSERT) { put("rows", J.array(lines, J::line)) } }
        override suspend fun deleteFor(expenseId: Long) { dao(C.LINES_DELETE) { put("expenseId", expenseId) } }
    }

    val bankLines = object : BankLineDao {
        override fun observeAll(): Flow<List<BankLine>> = live { getAll() }
        override suspend fun open(): List<BankLine> = paged(C.BANK_OPEN, J::bankLine, bankOldestFirst)
        override suspend fun getAll(): List<BankLine> = paged(C.BANK_ALL, J::bankLine, bankNewestFirst)
        override suspend fun openIncoming(): List<BankLine> = paged(C.BANK_OPEN_INCOMING, J::bankLine, bankOldestFirst)
        override fun observeOpenIncoming(): Flow<List<BankLine>> = live { openIncoming() }
        override suspend fun getById(id: Long): BankLine? = one(C.BANK_BY_ID, J::bankLine) { put("id", id) }
        /** A Kontor before 771 does not know the call and has no such payments: nothing to show, no missed answer. */
        override suspend fun added(): List<BankLine> = try { J.list(dao(C.BANK_ADDED) as JSONArray?, J::bankLine) } catch (e: KontorRefused) {
            if (e.message != C.UNKNOWN_CALL) unanswered(e)
            emptyList()
        }
        override fun observeAdded(): Flow<List<BankLine>> = live { added() }
        override suspend fun deleteAdded(id: Long): Int = long(dao(C.BANK_DELETE_ADDED) { put("id", id) }).toInt()
        override suspend fun insert(line: BankLine): Long = long(dao(C.BANK_INSERT) { put("row", J.bankLine(line)) })
        override suspend fun setStatus(id: Long, status: String, invoiceId: Long?) { dao(C.BANK_SET_STATUS) { put("id", id); put("status", status); put("invoiceId", invoiceId ?: JSONObject.NULL) } }
    }

    val mappings = object : BankCsvMappingDao {
        override suspend fun get(signature: String): String? = try { dao(C.MAPPING_GET) { put("signature", signature) } as String? } catch (e: KontorRefused) { unanswered(e); null }
        override suspend fun put(m: BankCsvMapping) { dao(C.MAPPING_PUT) { put("row", J.mapping(m)) } }
    }

    /**
     * One receipt in one call. [newFile] is in Kontor already; its fingerprint makes a repeat with another photo another save.
     * An older Kontor does not know the call and has stored nothing: it gets the single steps, corrections first.
     */
    suspend fun saveReceipt(save: ReceiptSave, newFile: String?): Long {
        val build: JSONObject.() -> Unit = {
            put("row", J.expense(save.row)); put("lines", save.lines?.let { J.array(it, J::line) } ?: JSONObject.NULL)
            put("corrections", J.array(save.corrections, J::correction)); put("photo", newFile?.let(::fingerprint) ?: "")
            save.seen?.let { s -> put(C.SEEN, JSONObject().put("row", J.expense(s.row)).put("lines", J.array(s.lines, J::line))) }
        }
        return try { long(if (save.row.id == 0L) create(C.EXPENSE_SAVE, build) else dao(C.EXPENSE_SAVE, build)) } catch (e: KontorRefused) {
            if (e.message != C.UNKNOWN_CALL) throw e
            save.corrections.forEach { expenses.insertCorrection(it) }
            val id = expenses.upsert(save.row).let { if (save.row.id != 0L) save.row.id else it }
            save.lines?.let { rows ->
                if (save.row.id != 0L) lines.deleteFor(id)
                if (rows.isNotEmpty()) lines.insertAll(rows.map { it.copy(id = 0, expenseId = id) })
            }
            id
        }
    }
    private fun fingerprint(name: String): String = File(Belege.dir(context), name).takeIf { it.isFile }?.readBytes()
        ?.let { java.security.MessageDigest.getInstance("SHA-256").digest(it).joinToString("") { b -> "%02x".format(b) } }.orEmpty()

    // Same accessor names as the Room database, so the shared code (app.database.expenseDao() …) compiles unchanged.
    fun expenseDao(): ExpenseDao = expenses
    fun bankStatementDao(): BankStatementDao = statements
    fun expenseLineDao(): ExpenseLineDao = lines
    fun bankLineDao(): BankLineDao = bankLines
    fun bankCsvMappingDao(): BankCsvMappingDao = mappings
}
