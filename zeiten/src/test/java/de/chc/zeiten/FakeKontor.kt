package de.chc.zeiten

import android.os.Bundle
import androidx.room.Room
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.data.ZeitenLocalDatabase
import de.chc.rechnung.zeiten.ZeitenDaoCalls
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import de.chc.verbund.KontorZeitenContract as C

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
        r.call = { method, arg, _ ->
            synchronized(requests) { requests += method }
            when (method) {
                C.DAO -> runBlocking { ZeitenDaoCalls.run(db.projectDao(), db.timeEntryDao(), JSONObject(arg!!)) }.let { bus.tryEmit(Unit); json(it) }
                C.HANDBACK -> handback(JSONObject(arg!!))?.let { json(JSONObject().put("ok", it)) }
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
