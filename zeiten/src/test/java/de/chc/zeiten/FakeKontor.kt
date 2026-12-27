package de.chc.zeiten

import android.os.Bundle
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

    private fun json(o: JSONObject) = C.bundle(o.toString())

    fun install(): FakeKontor {
        val r = app.database
        r.kontorPackage = { "de.chc.rechnung" }
        r.changes = { flow { emit(Unit); bus.collect { emit(Unit) } } }
        r.call = { method, arg, extras ->
            synchronized(requests) { requests += method }
            when (method) {
                C.DAO -> runBlocking {
                    val request = JSONObject(arg!!)
                    VerbundPaging.request(extras)?.let { ZeitenDaoCalls.page(db.zeitenPageDao(), request, it) }
                        // In one transaction, as in Kontor (KontorZeitenHandlers.dao): nothing gets in between the look and the write.
                        ?: json(db.withTransaction { ZeitenDaoCalls.run(db.projectDao(), db.timeEntryDao(), request) })
                }.also { bus.tryEmit(Unit) }
                C.HANDBACK -> handback(JSONObject(arg!!))?.let { json(if (it.has("error")) it else JSONObject().put("ok", it)) }
                else -> others(method, arg)
            }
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
