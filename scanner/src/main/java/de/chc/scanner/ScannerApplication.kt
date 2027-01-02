package de.chc.scanner

import android.app.Application
import android.content.Context
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.FontChoice
import de.chc.rechnung.ui.theme.StyleChoice
import de.chc.rechnung.ui.theme.UiChoiceSource
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * M #34: the Scanner uses the shared theme from :ui-kit and looks like the user's Kontor (style, dark mode, font),
 * read over the Verbund (`ui.look`, same keys as the theme). Without Kontor: the defaults (Nordlicht II, system, standard).
 * The last answer is kept, so the look stays when Kontor is briefly unreachable.
 */
class ScannerApplication : Application(), UiChoiceSource {
    private val prefs by lazy { getSharedPreferences("scanner_look", Context.MODE_PRIVATE) }
    private val choices by lazy { MutableStateFlow(LOOK_DEFAULTS.mapValues { (k, d) -> prefs.getString(k, d) ?: d }) }

    override fun uiChoice(key: String, default: String): Flow<String> = choices.map { it[key] ?: default }

    override fun onCreate() {
        super.onCreate()
        // A small file that can't be read is set aside before anything opens it (773).
        de.chc.rechnung.ui.components.DamagedFiles.setAside(this)
    }

    /** Reads Kontor's look; call off the main thread. Kontor missing → defaults; Kontor not answering → keep the last. */
    fun refreshLook() {
        val pkg = KontorClient.kontorPackage(this)
        val look = if (pkg == null) LOOK_DEFAULTS
        else runCatching { Verbund.call(this, pkg, LOOK_METHOD) }.getOrNull()
            ?.let { b -> LOOK_DEFAULTS.mapValues { (k, d) -> b.getString(k) ?: d } } ?: return
        prefs.edit().apply { look.forEach { (k, v) -> putString(k, v) } }.apply()
        choices.value = look
    }

    companion object {
        /** Kontor's KontorLookContract.METHOD. */
        const val LOOK_METHOD = "ui.look"
        val LOOK_DEFAULTS: Map<String, String> get() = mapOf(
            StyleChoice.KEY to StyleChoice.DEFAULT, DarkChoice.KEY to DarkChoice.SYSTEM, FontChoice.KEY to FontChoice.STANDARD,
        )
    }
}
