package de.chc.rechnung.verbund

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.zeiten.ZeitenHandoverContract
import de.chc.rechnung.zeiten.ZeitenTransfer
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * After the move, Kontor's projects and time_entries are a read-only mirror of the Zeiten app (same as Z's
 * BelegeMirror). Refreshed before the backup and whenever Kontor shows Zeiten data, so Kontor's screens, invoice
 * links and the „Gesamtsicherung“ stay current. If the Zeiten app is not reachable, the last mirror is used.
 */
object ZeitenMirror {
    /** Test hooks (Robolectric has no second app). */
    @Volatile var openPart: (Context, String) -> java.io.InputStream? = { ctx, pkg ->
        ctx.contentResolver.openInputStream(Verbund.providerUri(pkg).buildUpon().appendEncodedPath(ZeitenHandoverContract.PATH_PART).build())
    }
    @Volatile var zeitenApp: (Context) -> String? = { Verbund.findSibling(it, Verbund.ZEITEN_PACKAGES) }

    /** True if the mirror is now current. False if nothing was moved or the Zeiten app did not answer (mirror unchanged). */
    suspend fun refresh(app: RechnungApp): Boolean = withContext(Dispatchers.IO) {
        val movedAt = ZeitenMoved.movedAt(app)
        if (movedAt == 0L) return@withContext false
        val pkg = zeitenApp(app) ?: return@withContext false
        // Only from the Zeiten app that took this data over (its record = our confirm time).
        runCatching {
            openPart(app, pkg)!!.use { ZeitenTransfer.read(app.database.openHelper.writableDatabase, it, replace = true, accept = { at -> at == movedAt }) }
        }.isSuccess
    }
}
