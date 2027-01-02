package de.chc.rechnung.data

import android.content.Context
import android.os.Bundle
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ProjectDao
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.TimeEntryDao
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ZeitenJson as J
import de.chc.verbund.KontorConnection
import de.chc.verbund.StrictReads
import de.chc.verbund.StrictReadsKey
import de.chc.verbund.FormKey
import de.chc.verbund.PendingRequests
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundChanges
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import de.chc.verbund.KontorZeitenContract as C

/** A Kontor refusal of a save, with Kontor's German text. An IllegalArgumentException, so the shared editors show it. */
class KontorRefused(message: String) : IllegalArgumentException(message)

/** Kontor changed the entry after this app had read it. Nothing was stored; [AppDatabase.withTransaction] reads again. No [KontorRefused]: that one becomes a message on the way. */
private class EntryChanged(message: String) : Exception(message)

/**
 * The Zeiten app's data, kept in Kontor's database (M #41, Claas 19.12.2026; same pattern as Z's Belege app). It keeps
 * Kontor's class name and DAO accessors, so the shared Zeiten code (`app.database.projectDao()` …) is unchanged: every
 * project/time-entry call goes to Kontor ([C.DAO]); customers, offers, orders and invoices are read over the Verbund
 * ([KontorData]). Lists refresh whenever Kontor reports a change ([VerbundChanges]).
 *
 * Reads never crash a screen: without Kontor they are empty. Saves throw [KontorRefused] (the editors show it); other
 * writes throw [Zeiten.Locked], which the delete and invoice paths already show.
 */
class AppDatabase(private val context: Context) {
    lateinit var kontor: KontorData
    fun customerDao() = kontor.customers
    fun productDao() = kontor.products
    fun offerDao() = kontor.offers
    fun orderDao() = kontor.orders
    fun invoiceDao() = kontor.invoices
    fun invoiceTemplateDao() = kontor.templates
    fun projectDao(): ProjectDao = projects
    fun timeEntryDao(): TimeEntryDao = entries

    /**
     * The shared code wraps multi-step changes in Room's withTransaction; this member wins over that extension. Each
     * call is all-or-nothing in Kontor; the steps that must never be split are single calls: a crew entry is one
     * [C.ENTRIES_UPSERT_ALL], a draft invoice links its hours in the same Kontor step ([C.DraftRequest.entryIds]).
     * 770: a read inside that gets no answer stops the change ([StrictReads]).
     *
     * One change at a time, reading included: two at once would both read the same hours and both store what is left of them.
     * A change inside a change belongs to it and does not wait. The next one starts only when the last call into Kontor is over,
     * also when the page was left. Kontor's own pages do not wait for this app: a changed entry carries what was read ([C.SEEN]), and if that is no longer true,
     * the change starts again from its reading ([again]). Whoever waits longer than [changeWaitMs] gets the calm message; nothing was sent by then.
     */
    suspend fun <R> withTransaction(block: suspend () -> R): R {
        kotlin.coroutines.coroutineContext[OneChange]?.let { return again(it, block) }
        var mine = false
        try {
            withTimeoutOrNull(changeWaitMs) { change.lock(); mine = true }
            if (!mine) throw Zeiten.Locked(C.NOT_SAVED)
            val one = OneChange()
            return withContext(StrictReads + one) { again(one, block) }
        } finally { if (mine) change.unlock() }
    }
    private val change = Mutex()
    private class OneChange : AbstractCoroutineContextElement(OneChange) {
        companion object : CoroutineContext.Key<OneChange>
        /** The entries as last read or stored in this change. */
        val seen = java.util.concurrent.ConcurrentHashMap<Long, TimeEntry>()
        val seenProjects = java.util.concurrent.ConcurrentHashMap<Long, Project>()
        /** Calls that stored something, or may have. */
        @Volatile var stored = 0
    }

    /** Repeats a change that met [EntryChanged], but only while it has stored nothing: a step that is done must not be done twice. */
    private suspend fun <R> again(change: OneChange, block: suspend () -> R): R {
        val before = change.stored
        repeat(TRIES) {
            try { return block() } catch (e: EntryChanged) {
                if (change.stored != before) throw Zeiten.Locked(e.message ?: C.NOT_SAVED)
            }
        }
        throw Zeiten.Locked(C.NOT_SAVED)
    }
    private suspend fun theChange() = kotlin.coroutines.coroutineContext[OneChange]
    private suspend fun remember(list: List<TimeEntry>) = list.also { l -> theChange()?.let { c -> l.forEach { c.seen[it.id] = it } } }
    /** The row as sent, a changed one with what was read of it. */
    private suspend fun sent(e: TimeEntry): JSONObject = J.entry(e).apply {
        if (e.id != 0L) theChange()?.seen?.get(e.id)?.let { put(C.SEEN, JSONObject().put("minutes", it.minutes).put("invoiceId", it.invoiceId ?: JSONObject.NULL).put("row", J.entry(it))) }
    }
    private suspend fun sent(p: Project): JSONObject = J.project(p).apply {
        if (p.id != 0L) theChange()?.seenProjects?.get(p.id)?.let { put(C.SEEN, JSONObject().put("row", J.project(it))) }
    }
    /** Changed by tests only. */
    @Volatile var changeWaitMs = 10_000L

    /** Test hooks (Robolectric has no second app). */
    @Volatile var call: (String, String?, Bundle?) -> Bundle? = { method, arg, extras ->
        val pkg = kontorPackage() ?: throw KontorRefused(C.NO_KONTOR)
        Verbund.call(context, pkg, method, arg, extras)
    }
    @Volatile var kontorPackage: () -> String? = { Verbund.findSibling(context, Verbund.KONTOR_PACKAGES) }
    @Volatile var changes: () -> Flow<Unit> = {
        VerbundChanges.changes(context, kontorPackage() ?: Verbund.KONTOR_PACKAGES.first(), VerbundChanges.ZEITEN)
    }

    private fun answer(b: Bundle?): Any? {
        val o = JSONObject(C.json(b) ?: throw KontorRefused(C.NO_KONTOR))
        if (o.optBoolean(C.CHANGED)) throw EntryChanged(C.NOT_SAVED)
        if (o.has("error")) throw KontorRefused(C.calm(o.optString("error")))
        return if (o.isNull("ok")) null else o.get("ok")
    }
    /** Anything unexpected (a garbled answer, an older Kontor) becomes a calm [KontorRefused], never a crash or raw text. */
    private suspend fun dao(op: String, build: JSONObject.() -> Unit = {}): Any? = withContext(Dispatchers.IO) {
        val writing = if (op in WRITING) theChange() else null
        try { writing?.let { it.stored++ }; answer(call(C.DAO, JSONObject().put("op", op).apply(build).toString(), null)) }
        catch (e: KontorRefused) { throw e }
        catch (e: EntryChanged) { writing?.let { it.stored-- }; throw e }
        catch (e: Exception) { throw KontorRefused(C.NOT_SAVED) }
    }
    /** A call that creates rows: the same save after a lost answer does not make them twice ([PendingRequests]). */
    private suspend fun create(op: String, build: JSONObject.() -> Unit): Any? = withContext(Dispatchers.IO) {
        theChange()?.let { it.stored++ }
        try {
            val arg = JSONObject().put("op", op).apply(build).toString()
            val sent = PendingRequests.send(context, C.DAO + arg, form = currentCoroutineContext()[FormKey]?.value) { call(C.DAO, arg, it) }
            answer(sent ?: throw KontorRefused("${C.NO_KONTOR} ${C.MAYBE_SAVED}"))
        } catch (e: KontorRefused) { throw e }
        catch (e: Exception) { throw KontorRefused(C.NOT_SAVED) }
    }
    private suspend fun write(op: String, build: JSONObject.() -> Unit = {}): Any? =
        try { dao(op, build) } catch (e: KontorRefused) { throw Zeiten.Locked(e.message ?: C.NO_KONTOR) }
    private suspend fun <T> list(op: String, f: (JSONObject) -> T, build: JSONObject.() -> Unit = {}): List<T> =
        try { J.list(dao(op, build) as JSONArray?, f) } catch (e: KontorRefused) { unanswered(e); emptyList() }
    /** A long list in pages ([VerbundPaging]). A page without an answer fails the whole read: never a part as if all. */
    private suspend fun <T> paged(op: String, f: (JSONObject) -> T, order: Comparator<T>, build: JSONObject.() -> Unit = {}): List<T> =
        try {
            withContext(Dispatchers.IO) {
                try {
                    val request = JSONObject().put("op", op).apply(build).toString()
                    VerbundPaging.all(VerbundPaging.ROWS) { extras ->
                        val b = call(C.DAO, request, extras)
                        J.list(answer(b) as JSONArray?, f) to VerbundPaging.next(b!!)
                    }.sortedWith(order)
                } catch (e: KontorRefused) { throw e }
                catch (e: Exception) { throw KontorRefused(C.NOT_SAVED) }
            }
        } catch (e: KontorRefused) { unanswered(e); emptyList() }

    private suspend fun <T> one(op: String, f: (JSONObject) -> T, build: JSONObject.() -> Unit = {}): T? =
        try { (dao(op, build) as JSONObject?)?.let(f) } catch (e: KontorRefused) { unanswered(e); null }
    private suspend fun unanswered(e: KontorRefused) {
        if (kotlin.coroutines.coroutineContext[StrictReadsKey] != null) throw Zeiten.Locked(e.message ?: C.NO_KONTOR)
        KontorConnection.reportFailedRead()
    }
    private fun long(v: Any?) = (v as? Number)?.toLong() ?: throw KontorRefused(C.NOT_SAVED)
    private fun int(v: Any?) = (v as? Number)?.toInt() ?: 0
    private fun <T> live(load: suspend () -> T): Flow<T> = merge(changes(), KontorConnection.retries.drop(1).map { }).map { load() }.flowOn(Dispatchers.IO)

    // Same order as the Room queries, so lists look the same as in Kontor.
    private val projectOrder = compareBy<Project>({ it.isClosed }, { it.name.lowercase() })

    private val projects = object : ProjectDao {
        override fun observeAll(): Flow<List<Project>> = live { getAll() }
        override suspend fun getAll(): List<Project> = paged(C.PROJECTS_ALL, J::project, projectOrder)
        override suspend fun getById(id: Long): Project? = one(C.PROJECT_BY_ID, J::project) { put("id", id) }.also { p -> theChange()?.seenProjects?.let { if (p == null) it.remove(id) else it[id] = p } }
        override fun observe(id: Long): Flow<Project?> = live { getById(id) }
        override suspend fun forOffer(offerId: Long): Project? = one(C.PROJECT_FOR_OFFER, J::project) { put("offerId", offerId) }
        override suspend fun forOrder(orderId: Long): Project? = one(C.PROJECT_FOR_ORDER, J::project) { put("orderId", orderId) }
        override suspend fun forCustomer(customerId: Long): List<Project> =
            list(C.PROJECTS_FOR_CUSTOMER, J::project) { put("customerId", customerId) }.sortedWith(projectOrder)
        override suspend fun countForCustomer(customerId: Long): Int =
            try { int(dao(C.PROJECTS_COUNT_FOR_CUSTOMER) { put("customerId", customerId) }) } catch (e: KontorRefused) { unanswered(e); 0 }
        override suspend fun upsert(p: Project): Long {
            val row = sent(p)
            return long(if (p.id == 0L) create(C.PROJECT_UPSERT) { put("row", row) } else dao(C.PROJECT_UPSERT) { put("row", row) }).also { if (p.id != 0L) theChange()?.seenProjects?.set(p.id, p) }
        }
        override suspend fun delete(id: Long) { write(C.PROJECT_DELETE) { put("id", id) } }
    }

    private val entries = object : TimeEntryDao {
        private val newestFirst = compareByDescending<TimeEntry> { it.date }.thenByDescending { it.startMinute ?: -1 }.thenByDescending { it.id }
        override fun observeAll(): Flow<List<TimeEntry>> = live { getAll().sortedWith(newestFirst) }
        override fun observeForProject(projectId: Long): Flow<List<TimeEntry>> = live {
            forProject(projectId).sortedWith(compareByDescending<TimeEntry> { it.date }.thenBy { it.startMinute ?: -1 }.thenBy { it.id })
        }
        // Same order as the Room queries: pages come by id.
        override suspend fun forProject(projectId: Long): List<TimeEntry> =
            paged(C.ENTRIES_FOR_PROJECT, J::entry, compareBy<TimeEntry>({ it.date }, { it.startMinute ?: -1 }, { it.id })) { put("projectId", projectId) }.let { remember(it) }
        override suspend fun getAll(): List<TimeEntry> = paged(C.ENTRIES_ALL, J::entry, compareBy<TimeEntry>({ it.date }, { it.id })).let { remember(it) }
        override suspend fun getById(id: Long): TimeEntry? = one(C.ENTRY_BY_ID, J::entry) { put("id", id) }.also { remember(listOfNotNull(it)); if (it == null) theChange()?.seen?.remove(id) }
        override suspend fun forInvoice(invoiceId: Long): List<TimeEntry> = remember(list(C.ENTRIES_FOR_INVOICE, J::entry) { put("invoiceId", invoiceId) })
        override suspend fun releaseInvoice(invoiceId: Long): Int = int(write(C.ENTRIES_RELEASE_INVOICE) { put("invoiceId", invoiceId) })
        override suspend fun recentWorkers(): List<String> = try {
            (dao(C.RECENT_WORKERS) as JSONArray?)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        } catch (e: KontorRefused) { unanswered(e); emptyList() }
        override suspend fun upsert(e: TimeEntry): Long {
            val row = sent(e)
            return long(if (e.id == 0L) create(C.ENTRY_UPSERT) { put("row", row) } else dao(C.ENTRY_UPSERT) { put("row", row) })
                .also { if (e.id != 0L) remember(listOf(e)) }
        }
        override suspend fun upsertAll(list: List<TimeEntry>): List<Long> {
            val sent = list.map { sent(it) }
            val rows: JSONObject.() -> Unit = { put("rows", JSONArray(sent)) }
            val a = (if (list.all { it.id == 0L }) create(C.ENTRIES_UPSERT_ALL, rows) else dao(C.ENTRIES_UPSERT_ALL, rows)) as? JSONArray ?: throw KontorRefused(C.NOT_SAVED)
            remember(list.filter { it.id != 0L })
            return (0 until a.length()).map { a.getLong(it) }
        }
        override suspend fun markBilledBlock(ids: List<Long>, invoiceId: Long): Int = markBilled(ids, invoiceId)
        override suspend fun markBilled(ids: List<Long>, invoiceId: Long): Int =
            int(write(C.ENTRIES_MARK_BILLED) { put("ids", JSONArray(ids)); put("invoiceId", invoiceId) }).also { theChange()?.seen?.keys?.removeAll(ids.toSet()) }
        override suspend fun delete(id: Long) { write(C.ENTRY_DELETE) { put("id", id) } }
    }

    companion object {
        private const val TRIES = 3
        private val WRITING = setOf(C.PROJECT_UPSERT, C.PROJECT_DELETE, C.ENTRY_UPSERT, C.ENTRIES_UPSERT_ALL, C.ENTRIES_MARK_BILLED, C.ENTRIES_RELEASE_INVOICE, C.ENTRY_DELETE)
        fun create(context: Context): AppDatabase = AppDatabase(context.applicationContext).also { it.kontor = KontorData(context.applicationContext) }
    }
}
