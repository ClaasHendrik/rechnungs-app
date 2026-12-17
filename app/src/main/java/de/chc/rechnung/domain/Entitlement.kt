package de.chc.rechnung.domain

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * 747 (module session, block 2): what the user's subscription allows – the base for Stream A (Play Billing).
 *
 * Three states: trial, active, ended. „Ended“ makes the app read-only: reading, PDF, sharing, export and backup
 * always stay possible; creating and changing are blocked with one calm explanation page ([Abo.readOnly], checked in
 * one place – the editor wrapper in MainActivity). No price here: the price comes from the store later.
 *
 * Until a billing library is in (separate build, after the INTERNET/manifest decision D-8) the only source is the
 * debug switch under Betrieb › Testbereich, and the default is „aktiv“ – no tester is ever locked out by accident.
 */
interface Entitlement {
    enum class Stand(val label: String, val explanation: String) {
        TESTPHASE("Testphase", "Alles nutzbar, bis die Testphase endet."),
        AKTIV("Aktiv", "Abo läuft – alles nutzbar."),
        BEENDET("Beendet", "Nur noch Lesen: ansehen, PDF, teilen, exportieren und sichern geht; Neues anlegen und Ändern nicht.")
    }

    /** The current state; a real store implementation answers from its last known purchase. */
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
    private val state = mutableStateOf(Entitlement.Stand.AKTIV)
    val stand: Entitlement.Stand get() = state.value

    /** True when creating and changing are blocked (subscription ended). The one check editors go through. */
    val readOnly: Boolean get() = state.value == Entitlement.Stand.BEENDET

    fun load(context: Context) { state.value = source.stand(context) }

    /** Testbereich switch (debug source only). */
    fun setDebug(context: Context, stand: Entitlement.Stand) {
        DebugEntitlement.set(context, stand)
        state.value = stand
    }
}
