package de.chc.rechnung.domain

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * 747 (module session, block 2): what the user's subscription allows – the base for Stream A (Play Billing).
 *
 * Claas 17.12.2026: no time-limited trial. Two states: the free version with limits ([Kostenlos]: 3 customers,
 * 3 invoices each) and the subscription without limits. An ended subscription is the free version again – nothing
 * becomes read-only, nothing is hidden. No price here: the price comes from the store later.
 *
 * Until a billing library is in (separate build, after the INTERNET/manifest decision D-8) the only source is the
 * debug switch under Betrieb › Testbereich, and the default is „Abo“ – no tester meets a limit by accident.
 */
interface Entitlement {
    enum class Stand(val label: String, val explanation: String) {
        KOSTENLOS("Kostenlos", "Bis zu ${Kostenlos.KUNDEN} Kunden und je Kunde ${Kostenlos.RECHNUNGEN_JE_KUNDE} Rechnungen; alles andere ohne Grenze."),
        AKTIV("Abo", "Alles ohne Grenze.")
    }

    /** The current state; a real store implementation answers from its last known purchase (none or ended = KOSTENLOS). */
    fun stand(context: Context): Stand
}

/** Test source: the state set in the Testbereich, kept in its own SharedPreferences. */
object DebugEntitlement : Entitlement {
    private const val PREFS = "abo_debug"
    private const val KEY = "stand"
    override fun stand(context: Context): Entitlement.Stand =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.let { runCatching { Entitlement.Stand.valueOf(it) }.getOrNull() } ?: Entitlement.Stand.AKTIV

    fun set(context: Context, stand: Entitlement.Stand) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, stand.name).apply()
    }
}

/** The app's view of the subscription. Compose state, so screens follow a change at once. */
object Abo {
    var source: Entitlement = DebugEntitlement
    private val state by lazy { mutableStateOf(Entitlement.Stand.AKTIV) }
    val stand: Entitlement.Stand get() = state.value

    fun load(context: Context) { state.value = source.stand(context) }

    /** Testbereich switch (debug source only). */
    fun setDebug(context: Context, stand: Entitlement.Stand) {
        DebugEntitlement.set(context, stand)
        state.value = stand
    }
}
