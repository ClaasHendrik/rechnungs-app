package de.chc.rechnung

import kotlinx.coroutines.flow.first

/**
 * 741 (Z7): which modules show their entry points in the main app.
 *
 * Modules still in development stay in the code and the database (schema, backup, migrations are unaffected),
 * but every way into them from the main app is hidden while the switch is off. Testers then see the main app only.
 * The default comes from BuildConfig, so a build can turn a module on without code changes; tests that cover
 * a module's UI switch it on for themselves (GuideHarness resets it before every test).
 *
 * 745 (Claas 17.12.2026): „Belege & Ausgaben“ (receipts and bank statements paid BY the business) is a module the
 * user switches on under Betrieb › Module. It is Compose state, so every screen follows the switch at once.
 * Stored as ui choice [BELEGE_KEY]: "on", "off" or absent = "auto" (on only if receipts or statements exist, so an
 * update never hides data someone already keeps there). Data, backup and export are unaffected by the switch.
 */
object Modules {
    @Volatile var zeiten: Boolean = BuildConfig.MODULE_ZEITEN

    const val BELEGE_KEY = "module_belege"
    // Module session 747: created on first use, not when the object loads – a background read of [zeiten] (Home's
    // open-hours count) would otherwise create this state mid-composition ("state created after the snapshot").
    private val belegeState by lazy { androidx.compose.runtime.mutableStateOf(false) }
    var belege: Boolean
        get() = belegeState.value
        set(v) { belegeState.value = v }

    /** Reads the stored choice; "auto" turns the module on when the business already keeps receipts in the app. */
    suspend fun loadBelege(app: RechnungApp) {
        belege = when (app.settingsRepository.uiChoice(BELEGE_KEY, "auto").first()) {
            "on" -> true
            "off" -> false
            else -> hasBelegeData(app)
        }
    }

    suspend fun setBelege(app: RechnungApp, on: Boolean) {
        app.settingsRepository.setUiChoice(BELEGE_KEY, if (on) "on" else "off")
        belege = on
    }

    suspend fun hasBelegeData(app: RechnungApp): Boolean =
        app.database.expenseDao().getAll().isNotEmpty() || app.database.bankStatementDao().getAll().isNotEmpty()
}
