package de.chc.belege

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeHandoverContract
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.verbund.Verbund
import org.json.JSONObject

/**
 * Taking the Belege data over from Kontor (design §8). Kontor writes the part, this app imports it, checks counts and
 * gross total, and only then tells Kontor to keep its copy read-only. Repeatable: a failed or interrupted take-over
 * changes nothing in Kontor.
 */
object KontorHandover {
    data class Info(val kontorPackage: String, val kontor: BelegeTransfer.Summary, val movedAt: Long)

    sealed class Offer {
        /** Nothing to take over (Kontor holds no Belege, or they are already here). */
        data object None : Offer()
        /** Kontor holds Belege that are not here yet: offer the take-over; new entries wait until it is done. */
        data class Take(val info: Info) : Offer()
        /** Kontor still holds Belege but this app already has its own: no automatic merge – explain calmly. */
        data class Both(val info: Info) : Offer()
    }

    /** Overridable for tests (Robolectric has no second app). */
    @Volatile var info: (Context) -> Info? = ::askKontor

    fun askKontor(context: Context): Info? {
        val pkg = Verbund.findSibling(context, Verbund.KONTOR_PACKAGES) ?: return null
        val b = Verbund.call(context, pkg, BelegeHandoverContract.METHOD_INFO) ?: return null
        val summary = b.getString(BelegeHandoverContract.KEY_SUMMARY) ?: return null
        return Info(pkg, BelegeTransfer.Summary.fromJson(JSONObject(summary)), b.getLong(BelegeHandoverContract.KEY_MOVED_AT))
    }

    /** Kontor's confirm time of the take-over this app's data comes from (0 = none). Kontor mirrors only from that app. */
    fun tookOverAt(context: Context): Long = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_TOOK_OVER, 0L)
    private fun rememberTakeOver(context: Context, at: Long) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_TOOK_OVER, at).apply()
    private const val PREFS = "kontor_handover"
    private const val KEY_TOOK_OVER = "tookOverAt"

    fun offer(context: Context): Offer {
        val i = info(context) ?: return Offer.None
        if (i.kontor.isEmpty) return Offer.None
        val app = context.applicationContext as RechnungApp
        val here = BelegeTransfer.summary(app.localDatabase.openHelper.readableDatabase, context.filesDir)
        return when {
            here.isEmpty -> Offer.Take(i)                                   // first take-over, or again after a reinstall
            i.movedAt > 0L && i.movedAt == tookOverAt(context) -> Offer.None // this app holds the moved data
            here == i.kontor -> Offer.Take(i)                                // imported, but Kontor's confirmation got lost: confirm again
            else -> Offer.Both(i)                                            // own data next to Kontor's: no automatic merge
        }
    }

    /** Pulls the part from Kontor, imports and checks it, then confirms to Kontor. Throws on any problem (nothing confirmed). */
    @Volatile var openPart: (Context, String) -> java.io.InputStream? = { ctx, pkg ->
        ctx.contentResolver.openInputStream(Verbund.providerUri(pkg).buildUpon().appendEncodedPath(BelegeHandoverContract.PATH_PART).build())
    }
    /** Returns Kontor's confirm time (the pairing of this take-over). */
    @Volatile var confirm: (Context, String) -> Long = { ctx, pkg ->
        val b = Verbund.call(ctx, pkg, BelegeHandoverContract.METHOD_CONFIRM) ?: error("Kontor hat die Übernahme nicht bestätigt.")
        b.getLong(BelegeHandoverContract.KEY_MOVED_AT).also { check(it > 0L) { "Kontor hat die Übernahme nicht bestätigt." } }
    }

    fun take(context: Context, info: Info): BelegeTransfer.Summary {
        val app = context.applicationContext as RechnungApp
        // 761 (Z review): the import already happened and only the confirmation failed (Kontor closed, app killed) –
        // the same data is here, so confirm without importing it a second time.
        val here = BelegeTransfer.summary(app.localDatabase.openHelper.readableDatabase, context.filesDir)
        if (!here.isEmpty && here == info.kontor) { rememberTakeOver(context, confirm(context, info.kontorPackage)); return here }
        val input = openPart(context, info.kontorPackage) ?: error("Kontor hat keine Belege geliefert.")
        val got = input.use { BelegeTransfer.read(app.localDatabase.openHelper.writableDatabase, context.filesDir, it) }
        rememberTakeOver(context, confirm(context, info.kontorPackage))
        return got
    }
}
