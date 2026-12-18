package de.chc.rechnung.verbund

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeHandoverContract
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * After the move (design §8), Kontor's Belege tables are a read-only mirror of the Belege app. Before anything that
 * hands Belege on – tax-advisor export, export check, backup – Kontor refreshes the mirror from the Belege app, so the
 * export code and the backup („Gesamtsicherung“, design §5) stay unchanged and always carry the current receipts.
 * If the Belege app is not reachable, the last mirror is used (never an error, never data loss).
 */
object BelegeMirror {
    /** Test hooks (Robolectric has no second app). */
    @Volatile var openPart: (Context, String) -> java.io.InputStream? = { ctx, pkg ->
        ctx.contentResolver.openInputStream(Verbund.providerUri(pkg).buildUpon().appendEncodedPath(BelegeHandoverContract.PATH_PART).build())
    }
    @Volatile var belegeApp: (Context) -> String? = { Verbund.findSibling(it, Verbund.BELEGE_PACKAGES) }

    /** True if the mirror is now current. False if nothing was moved or the Belege app did not answer (mirror unchanged). */
    suspend fun refresh(app: RechnungApp): Boolean = withContext(Dispatchers.IO) {
        val movedAt = BelegeMoved.movedAt(app)
        if (movedAt == 0L) return@withContext false
        val pkg = belegeApp(app) ?: return@withContext false
        // Only from the Belege app that took this data over (its record = our confirm time). A reinstalled or other
        // Belege app never overwrites Kontor's copy.
        runCatching {
            openPart(app, pkg)!!.use { BelegeTransfer.read(app.database.openHelper.writableDatabase, app.filesDir, it, replace = true, accept = { at -> at == movedAt }) }
        }.isSuccess
    }

    /** Test hook: a call into the Belege app (Robolectric has no second app). */
    @Volatile var callBelege: (Context, String, String, android.os.Bundle?) -> android.os.Bundle? = { ctx, pkg, method, extras ->
        Verbund.call(ctx, pkg, method, null, extras)
    }

    /**
     * „Übungsdaten löschen“ after the move (M #36): the practice receipts live in the Belege app, so they are deleted
     * there too. Returns the number deleted there, or null when nothing was moved or the Belege app did not answer
     * (then the next refresh brings them back into the mirror – nothing is lost, the user can delete them in the Belege app).
     */
    suspend fun deletePractice(app: RechnungApp): Int? = withContext(Dispatchers.IO) {
        if (BelegeMoved.movedAt(app) == 0L) return@withContext null
        val pkg = belegeApp(app) ?: return@withContext null
        runCatching { callBelege(app, pkg, BelegeHandoverContract.METHOD_DELETE_PRACTICE, null)?.getInt(BelegeHandoverContract.KEY_IDS) }.getOrNull()
    }

    /** Level B: receipts that went out in the tax-advisor ZIP are marked in the Belege app too (where they can change). */
    suspend fun markExported(app: RechnungApp, ids: List<Long>, at: Long) = withContext(Dispatchers.IO) {
        if (ids.isEmpty() || BelegeMoved.movedAt(app) == 0L) return@withContext
        val pkg = belegeApp(app) ?: return@withContext
        callBelege(app, pkg, BelegeHandoverContract.METHOD_MARK_EXPORTED,
            android.os.Bundle().apply { putLongArray(BelegeHandoverContract.KEY_IDS, ids.toLongArray()); putLong(BelegeHandoverContract.KEY_AT, at) })
    }
}
