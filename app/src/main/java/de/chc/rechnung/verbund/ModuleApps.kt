package de.chc.rechnung.verbund

import android.content.Context
import android.content.Intent
import de.chc.verbund.Verbund

/**
 * 758 (module entry points, M's proposal 17.12. / S #30 point 3, built by Z): the separate Kontor apps that work with
 * the main app. Kontor sees them offline through the `<queries>` of the `:verbund` library; only apps signed like
 * Kontor count ([Verbund.findSibling]). Not installed → listed calmly under Betrieb › Zusatzbereiche, nothing on Start.
 */
object ModuleApps {
    data class ModuleApp(val name: String, val what: String, val packages: List<String>)

    val BELEGE = ModuleApp("Belege & Ausgaben", "Kassenbons, Quittungen und Kontoauszüge fotografieren und mit Kontor abgleichen.", Verbund.BELEGE_PACKAGES)
    val ZEITEN = ModuleApp("Zeiten & Projekte", "Arbeitszeiten je Projekt erfassen und in Rechnungen übernehmen.", Verbund.ZEITEN_PACKAGES)
    val SCANNER = ModuleApp("Scanner", "Papier fotografieren und als PDF an Kontor geben.", Verbund.SCANNER_PACKAGES)

    /** Einkauf (B5/B6): its data lives in Kontor's database, so removing the app loses nothing. */
    val EINKAUF = ModuleApp("Einkauf & Lager", "Lieferanten, Bestellungen, Lieferantenrechnungen und Lagerbestand. Die Daten liegen in Kontor " +
        "und sind in der Kontor-Datensicherung – auch wenn Sie die App wieder entfernen.", Verbund.EINKAUF_PACKAGES)

    val all = listOf(BELEGE, ZEITEN, SCANNER, EINKAUF)

    /** Package of the installed app (release or test build), or null. */
    fun installed(context: Context, app: ModuleApp): String? = Verbund.findSibling(context, app.packages)

    /** Opens the installed app; false if it is not there or cannot be started. */
    fun open(context: Context, app: ModuleApp): Boolean {
        val pkg = installed(context, app) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}
