package de.chc.zeiten

import android.content.Context

/**
 * What is left of the take-over from Kontor (761–762). Since M #41 (Claas 19.12.: all data in Kontor's database) the
 * app no longer takes data over; it only remembers the pairing of an earlier take-over, so „Daten an Kontor
 * zurückgeben“ can tell Kontor which of its read-only copies to make normal again.
 */
object ZeitenHandover {
    private const val PREFS = "kontor_handover"
    private const val KEY_TOOK_OVER = "tookOverAt"

    /** Kontor's confirm time of the take-over this app's old data comes from (0 = none). */
    fun tookOverAt(context: Context): Long = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_TOOK_OVER, 0L)
    /** Tests: as if an earlier take-over had happened. */
    internal fun rememberTakeOver(context: Context, at: Long) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_TOOK_OVER, at).apply()
    fun forget(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
}
