package de.chc.termine

import android.content.Context
import de.chc.verbund.KontorClient
import de.chc.verbund.KontorConnection
import de.chc.verbund.PendingRequests
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/**
 * Everything the Termine screens read and write, all of it in Kontor (M #46: no copy in the app).
 * A read answers null when Kontor does not answer (missing, other key, too old) and reports it
 * ([KontorConnection.reportFailedRead], the app then shows the retry notice); a write answers [C.Answer].
 */
interface TermineSource {
    suspend fun week(from: LocalDate, to: LocalDate): C.Week?
    /** What Kontor says about one appointment. Only [Found.Gone] may remove anything on the phone. */
    suspend fun find(id: Long): Found
    suspend fun get(id: Long): C.Termin? = (find(id) as? Found.There)?.termin
    suspend fun customers(): List<C.Kunde>?
    suspend fun links(customerId: Long): C.Links?
    suspend fun workers(): List<String>?
    suspend fun save(t: C.Termin): C.Answer<C.Termin>
    suspend fun delete(id: Long): C.Answer<Long>
    suspend fun skip(s: C.Skip): C.Answer<C.Termin>
    suspend fun done(d: C.Done): C.Answer<C.Termin>
}

/** [TermineSource.find]: there, clearly gone, or no usable answer (which says nothing about the appointment). */
sealed interface Found {
    data class There(val termin: C.Termin) : Found
    data object Gone : Found
    data object NoAnswer : Found
}

/** The real one: calls Kontor's Verbund provider (signature permission), off the main thread. */
class KontorTermineSource(
    private val context: Context,
    private val send: (String, String, String?, android.os.Bundle) -> android.os.Bundle? = { pkg, method, arg, extras -> Verbund.call(context, pkg, method, arg, extras) },
) : TermineSource {
    private suspend fun call(method: String, arg: String? = null): String? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching { C.json(Verbund.call(context, pkg, method, arg)) }.getOrNull()
    }

    /** A read without an answer is said on screen („Noch einmal versuchen“); it never counts as „nothing there“. */
    private fun <T : Any> T?.said(): T? = also { if (it == null) KontorConnection.reportFailedRead() }

    /** A new record: the same save after a lost answer does not make a second one ([PendingRequests]). */
    private suspend fun create(method: String, arg: String): String? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching { C.json(PendingRequests.send(context, method + arg) { Verbund.call(context, pkg, method, arg, it) }) }.getOrNull()
    }

    /** In pages ([VerbundPaging]), since a year or two of appointments is too much for one answer. All of it or nothing. */
    override suspend fun week(from: LocalDate, to: LocalDate): C.Week? = readWeek(from, to).said()

    private suspend fun readWeek(from: LocalDate, to: LocalDate): C.Week? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        val arg = C.rangeJson(C.Range(from.toString(), to.toString()))
        runCatching {
            val skips = ArrayList<C.Skip>()
            val termine = VerbundPaging.all(VerbundPaging.ROWS_WITH_LINES) { extras ->
                val answer = send(pkg, C.LIST, arg, extras)!!
                val json = C.json(answer)!!
                check(org.json.JSONObject(json).has("termine")) // an error answer is not an empty week
                val page = C.week(json)!!
                skips += page.skips
                page.termine to VerbundPaging.next(answer)
            }
            // Kontor's order: day, without a time first, time, id.
            C.Week(termine.sortedWith(compareBy<C.Termin>({ it.date }, { it.startMinute != null }, { it.startMinute ?: 0 }, { it.id })), skips)
        }.getOrNull()
    }
    /** Kontor answers „null“ for an appointment that is gone; anything else it cannot read is no answer. */
    override suspend fun find(id: Long): Found {
        val json = call(C.GET, id.toString())
        if (json == "null") return Found.Gone
        return json?.let(C::termin).said()?.let(Found::There) ?: Found.NoAnswer
    }

    override suspend fun customers(): List<C.Kunde>? = readCustomers().said()

    private suspend fun readCustomers(): List<C.Kunde>? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching {
            VerbundPaging.inOrder(VerbundPaging.all(VerbundPaging.ROWS) { extras ->
                val answer = send(pkg, C.CUSTOMERS, null, extras)!!
                val json = C.json(answer)!!
                VerbundPaging.sortable(json, C.kunden(json)) to VerbundPaging.next(answer)
            })
        }.getOrNull()
    }
    override suspend fun links(customerId: Long) = call(C.LINKS, customerId.toString()).said()?.let(C::links)
    override suspend fun workers() = call(C.WORKERS).said()?.let(C::workers)
    override suspend fun save(t: C.Termin) = C.answer(if (t.id == 0L) create(C.SAVE, C.terminJson(t)) else call(C.SAVE, C.terminJson(t)), C::termin)
    override suspend fun delete(id: Long) = C.answer(call(C.DELETE, id.toString()), C::deleted)
    override suspend fun skip(s: C.Skip) = C.answer(call(C.SKIP, C.skipJson(s)), C::termin)
    override suspend fun done(d: C.Done) = C.answer(call(C.DONE, C.doneJson(d)), C::termin)
}

/** Is Kontor there for us? Drives the calm notice at the top. */
typealias KontorState = de.chc.verbund.KontorConnection.State

fun kontorState(context: Context): KontorState = de.chc.verbund.KontorConnection.check(context)
