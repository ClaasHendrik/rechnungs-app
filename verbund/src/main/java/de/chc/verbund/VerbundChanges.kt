package de.chc.verbund

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Live updates for module data that lives in Kontor's database (Claas 19.12.: all app data in Kontor's DB; shared
 * pattern Z/S). Kontor calls `notifyChange(changedUri(kontor, module))` after every write to a module's tables – its
 * own screens included – and a module app turns that into a [Flow] with [changes], so its DAO flows reload.
 */
object VerbundChanges {
    const val BELEGE = "belege"
    const val ZEITEN = "zeiten"
    const val EINKAUF = "einkauf"
    const val TERMINE = "termine"

    fun changedUri(kontorPackage: String, module: String): Uri =
        Uri.parse("content://${Verbund.authority(kontorPackage)}/changed/$module")

    /** Emits once at once and then on every change Kontor reports for [module]. Never throws. */
    fun changes(context: Context, kontorPackage: String, module: String): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(changedUri(kontorPackage, module), true, observer)
        }.isSuccess
        trySend(Unit)
        awaitClose { if (registered) runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }.conflate()
}
