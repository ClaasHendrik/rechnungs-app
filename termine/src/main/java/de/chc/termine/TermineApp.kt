package de.chc.termine

import android.app.Application
import android.content.Context
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.FontChoice
import de.chc.rechnung.ui.theme.StyleChoice
import de.chc.rechnung.ui.theme.UiChoiceSource
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The Termine app: data from Kontor ([source]); the look from Kontor too (style, dark mode, font – as in Scanner/Zeiten). */
class TermineApp : Application(), UiChoiceSource {
    /** Replaced by a fake in tests. */
    @Volatile var source: TermineSource = KontorTermineSource(this)
    /** Replaced in tests (Robolectric has no Kontor). */
    @Volatile var kontor: (Context) -> KontorState = ::kontorState
    /** Every change Kontor reports for the appointment tables (also changes made in Kontor or by another device's restore). Replaced in tests. */
    @Volatile var changes: () -> Flow<Unit> = {
        VerbundChanges.changes(this, KontorClient.kontorPackage(this) ?: Verbund.KONTOR_PACKAGES.first(), VerbundChanges.TERMINE)
    }

    private val prefs by lazy { getSharedPreferences("termine_look", Context.MODE_PRIVATE) }
    private val choices by lazy { MutableStateFlow(LOOK_DEFAULTS.mapValues { (k, d) -> prefs.getString(k, d) ?: d }) }

    override fun uiChoice(key: String, default: String): Flow<String> = choices.map { it[key] ?: default }

    /** Reads Kontor's look; call off the main thread. Kontor missing → defaults; not answering → keep the last. */
    fun refreshLook() {
        val pkg = KontorClient.kontorPackage(this)
        val look = if (pkg == null) LOOK_DEFAULTS
        else runCatching { Verbund.call(this, pkg, LOOK_METHOD) }.getOrNull()
            ?.let { b -> LOOK_DEFAULTS.mapValues { (k, d) -> b.getString(k) ?: d } } ?: return
        prefs.edit().apply { look.forEach { (k, v) -> putString(k, v) } }.apply()
        choices.value = look
    }

    private val viewPrefs by lazy { getSharedPreferences("termine_view", Context.MODE_PRIVATE) }
    /** „Ansicht“ (Claas Q4): null = not chosen yet → Mitarbeiter on a tablet, Woche on a phone. */
    var view: String?
        get() = viewPrefs.getString("view", null)
        set(v) { viewPrefs.edit().putString("view", v).apply() }

    companion object {
        const val LOOK_METHOD = "ui.look"
        val LOOK_DEFAULTS: Map<String, String> get() = mapOf(
            StyleChoice.KEY to StyleChoice.DEFAULT, DarkChoice.KEY to DarkChoice.SYSTEM, FontChoice.KEY to FontChoice.STANDARD,
        )
    }
}
