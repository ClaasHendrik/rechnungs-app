package de.chc.belege

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeDaoCalls
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

/**
 * A stand-in Kontor for the Belege app's tests (Robolectric has no second app): the same shared DAO dispatch Kontor
 * runs ([BelegeDaoCalls]), on a scratch in-memory database, and change notices after every call.
 */
class FakeKontor(private val app: RechnungApp) {
    val db: BelegeDatabase = Room.inMemoryDatabaseBuilder(app, BelegeDatabase::class.java).allowMainThreadQueries().build()
    val files = File(app.cacheDir, "fake-kontor").apply { deleteRecursively(); mkdirs() }
    private val bus = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
    /** Answer for [C.HANDBACK] (tests set it); null = Kontor does not answer. */
    @Volatile var handback: (JSONObject) -> JSONObject? = { null }
    val requests = mutableListOf<String>()
    /** The name Kontor stores a file under. */
    @Volatile var storedAs: (String) -> String = { it }
    /** False = a Kontor from before the receipt was saved in one step. */
    @Volatile var knowsSave = true

    private fun json(o: JSONObject) = Bundle().apply { putString(C.KEY_JSON, o.toString()) }

    fun install(): FakeKontor {
        val r = app.database
        r.kontorPackage = { "de.chc.rechnung" }
        r.changes = { flow { emit(Unit); bus.collect { emit(Unit) } } }
        r.call = { method, arg, extras ->
            synchronized(requests) { requests += method }
            when (method) {
                C.DAO -> runBlocking {
                    val request = JSONObject(arg!!)
                    VerbundPaging.request(extras)?.let { BelegeDaoCalls.page(db.belegePageDao(), request, it) }
                        ?: if (!knowsSave && request.getString("op") == C.EXPENSE_SAVE) json(JSONObject().put("error", C.UNKNOWN_CALL))
                        else json(db.withTransaction { BelegeDaoCalls.run(db.expenseDao(), db.bankStatementDao(), db.expenseLineDao(), db.bankLineDao(), db.bankCsvMappingDao(), request) })
                }.also { bus.tryEmit(Unit) }
                C.ADD_FILE -> {
                    val pfd = extras!!.getParcelable<ParcelFileDescriptor>(C.KEY_FILE)!!
                    pfd.use { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> File(files, storedAs(arg!!)).writeBytes(s.readBytes()) } }
                    json(JSONObject().put("ok", storedAs(arg!!)))
                }
                C.FILE -> File(files, arg!!).takeIf { it.isFile }?.let { Bundle().apply { putParcelable(C.KEY_FILE, ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY)) } }
                    ?: json(JSONObject().put("error", "fehlt"))
                C.HANDBACK -> handback(JSONObject(arg!!))?.let { json(if (it.has("error")) it else JSONObject().put("ok", it)) }
                else -> null
            }
        }
        return this
    }
}
