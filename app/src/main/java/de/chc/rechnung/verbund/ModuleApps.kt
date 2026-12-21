package de.chc.rechnung.verbund

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.first

/**
 * 758 (module entry points, M's proposal 17.12. / S #30 point 3, built by Z): the separate Kontor apps that work with
 * the main app. Kontor sees them offline through the `<queries>` of the `:verbund` library; only apps signed like
 * Kontor count ([Verbund.findSibling]). Not installed → listed calmly under Mehr › Zusatzbereiche, nothing on Start.
 */
object ModuleApps {
    /** [short]: one line for Mehr › Zusatz-Apps (storyboard proposal 4). */
    data class ModuleApp(val name: String, val what: String, val packages: List<String>, val short: String = what)

    val BELEGE = ModuleApp("Belege & Ausgaben", "Kassenbons, Quittungen und Kontoauszüge fotografieren und mit Kontor abgleichen.", Verbund.BELEGE_PACKAGES,
        "Kassenbons, Quittungen und Kontoauszüge")
    val ZEITEN = ModuleApp("Zeiten & Projekte", "Arbeitszeiten je Projekt erfassen und in Rechnungen übernehmen.", Verbund.ZEITEN_PACKAGES,
        "Arbeitszeiten je Projekt erfassen")
    val SCANNER = ModuleApp("Scanner", "Papier fotografieren und als PDF an Kontor geben.", Verbund.SCANNER_PACKAGES,
        "Papier fotografieren, als PDF an Kontor geben")

    /** Einkauf (B5/B6): its data lives in Kontor's database, so removing the app loses nothing. */
    val EINKAUF = ModuleApp("Einkauf & Lager", "Lieferanten, Bestellungen, Lieferantenrechnungen und Lagerbestand. Die Daten liegen in Kontor " +
        "und sind in der Kontor-Datensicherung – auch wenn Sie die App wieder entfernen.", Verbund.EINKAUF_PACKAGES,
        "Lieferanten, Bestellungen und Lagerbestand")

    /** Termine (19.12.2026, M #46): data in Kontor's database, like Einkauf. */
    val TERMINE = ModuleApp("Termine", "Einsätze, Lieferungen und Besichtigungen für die Woche planen – auch wer wann wo ist. Die Daten liegen " +
        "in Kontor und sind in der Kontor-Datensicherung – auch wenn Sie die App wieder entfernen.", Verbund.TERMINE_PACKAGES,
        "Einsätze und Lieferungen der Woche planen")

    val all = listOf(BELEGE, ZEITEN, SCANNER, EINKAUF, TERMINE)

    /** Package of the installed app (release or test build), or null. */
    fun installed(context: Context, app: ModuleApp): String? = Verbund.findSibling(context, app.packages)

    /**
     * Storyboard proposal 1 (Claas 19.12.2026): „Wenn die Zusatz-App da ist: in der App öffnen / in Kontor bleiben“.
     * Default: in the app. Stored as a UI choice; a Compose state so Start and Mehr follow a change at once.
     */
    const val OPEN_IN_APP_KEY = "zusatz_apps_open"
    private val openInAppState by lazy { androidx.compose.runtime.mutableStateOf(true) }
    var openInApp: Boolean
        get() = openInAppState.value
        set(v) { openInAppState.value = v }

    suspend fun loadOpenInApp(app: de.chc.rechnung.RechnungApp) {
        openInApp = app.settingsRepository.uiChoice(OPEN_IN_APP_KEY, "app").first() != "kontor"
    }

    suspend fun setOpenInApp(app: de.chc.rechnung.RechnungApp, inApp: Boolean) {
        openInApp = inApp // the screen follows at once; the stored choice follows
        app.settingsRepository.setUiChoice(OPEN_IN_APP_KEY, if (inApp) "app" else "kontor")
    }

    /**
     * Opens the installed app; false if it is not there or cannot be started. From an Activity the app opens in
     * Kontor's task (storyboard proposal 2), so Back returns to Kontor. [startNew]: straight into its new-entry form.
     */
    fun open(context: Context, app: ModuleApp, startNew: Boolean = false, customerId: Long? = null, orderId: Long? = null): Boolean {
        val pkg = installed(context, app) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        if (startNew) launch.putExtra(Verbund.EXTRA_START, Verbund.START_NEW)
        customerId?.let { launch.putExtra(Verbund.EXTRA_CUSTOMER_ID, it) }
        orderId?.let { launch.putExtra(Verbund.EXTRA_ORDER_ID, it) }
        if (isActivity(context)) launch.putExtra(Verbund.EXTRA_FROM_KONTOR, true)
        // getLaunchIntentForPackage sets NEW_TASK itself; from an Activity it is taken away again.
        if (isActivity(context)) launch.flags = launch.flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv() else launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    /** [open] when the user wants the extra app ([openInApp]) and it is installed; false = stay in Kontor. */
    fun openIfWanted(context: Context, app: ModuleApp, startNew: Boolean = false): Boolean = openInApp && open(context, app, startNew)

    private fun isActivity(context: Context): Boolean {
        var c: Context? = context
        while (c is ContextWrapper) { if (c is Activity) return true; c = c.baseContext }
        return false
    }
}
