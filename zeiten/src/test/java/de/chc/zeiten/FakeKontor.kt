package de.chc.zeiten

import android.os.Bundle
import de.chc.verbund.KontorMark
import androidx.room.Room
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.data.ZeitenLocalDatabase
import de.chc.rechnung.zeiten.ZeitenDaoCalls
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.VerbundPaging

/**
 * A stand-in Kontor for the Zeiten app's tests (Robolectric has no second app; same idea as Z's Belege FakeKontor):
 * the shared DAO dispatch Kontor runs ([ZeitenDaoCalls]) on a scratch in-memory database, change notices after every
 * call, and [others] for Kontor's customers, offers, orders and drafts.
 */
class FakeKontor(private val app: RechnungApp, private val others: (String, String?) -> Bundle? = { _, _ -> null }) {
    val db: ZeitenLocalDatabase = Room.inMemoryDatabaseBuilder(app, ZeitenLocalDatabase::class.java).allowMainThreadQueries().build()
    private val bus = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
    /** Answer for [C.HANDBACK] (tests set it); null = Kontor does not answer. */
    @Volatile var handback: (JSONObject) -> JSONObject? = { null }
    val requests = mutableListOf<String>()
    /** As Kontor since 773: every answer carries it, a write from pages of another one is refused. Null = an older Kontor. */
    @Volatile var mark: String? = null

    private fun marked(method: String, arg: String?, extras: Bundle?, answer: () -> Bundle?): Bundle? {
        val now = mark ?: return answer()
        val sent = KontorMark.carry(extras)?.getString(KontorMark.KEY_MARK)
        val op = if (method == C.DAO) JSONObject(arg!!).getString("op") else method
        val writes = listOf("upsert", "delete", "markBilled", "release", "handback", "draftFromProject").any { it in op }
        val b = if (writes && sent != null && sent != now) Bundle().apply { putBoolean(KontorMark.KEY_REFUSED, true) } else answer() ?: return null
        b.putString(KontorMark.KEY_MARK, now)
        return KontorMark.receive(b)
    }

    private fun json(o: JSONObject) = C.bundle(o.toString())

    fun install(): FakeKontor {
        val r = app.database
        r.kontorPackage = { "de.chc.rechnung" }
        r.changes = { flow { emit(Unit); bus.collect { emit(Unit) } } }
        r.call = { method, arg, extras ->
            synchronized(requests) { requests += method }
            marked(method, arg, extras) { when (method) {
                C.DAO -> runBlocking {
                    val request = JSONObject(arg!!)
                    VerbundPaging.request(extras)?.let { ZeitenDaoCalls.page(db.zeitenPageDao(), request, it) }
                        // In one transaction, as in Kontor (KontorZeitenHandlers.dao): nothing gets in between the look and the write.
                        ?: json(db.withTransaction { ZeitenDaoCalls.run(db.projectDao(), db.timeEntryDao(), request) })
                }.also { bus.tryEmit(Unit) }
                C.HANDBACK -> handback(JSONObject(arg!!))?.let { json(if (it.has("error")) it else JSONObject().put("ok", it)) }
                else -> others(method, arg)
            } }
        }
        KontorData.call = { _, m, a, _ -> others(m, a) }
        return this
    }

    /** As if Kontor were missing. */
    fun uninstall() {
        app.database.call = { _, _, _ -> null }
        app.database.kontorPackage = { null }
        KontorData.call = { _, _, _, _ -> null }
    }
}
