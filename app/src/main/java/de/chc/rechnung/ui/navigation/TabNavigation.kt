package de.chc.rechnung.ui.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/**
 * Bottom-bar navigation rules.
 *  - 721 (Claas 07.12.2026, D-10): "Home is home" – the start page entry always shows the start page; screens opened
 *    from Home belong to their tab ([openInTab]); after a fresh app start every tab begins on its start page.
 *  - 745 (Claas 17.12.2026, option C, changes interface rule 1): a tap on an area ALWAYS opens that area's own start
 *    page. The pages the user left there are kept (saved state, so even memory-only input survives) and offered as
 *    „Zurück zu: <Seite>“ ([resumeLabel], [resume]); the offer disappears as soon as the user goes elsewhere in that
 *    area. Tapping the active area again still returns to its start page.
 *
 * Background: the graph is flat with the start page at the bottom of every stack. Leaving an area pops it with
 * `saveState`; entering it navigates to its root without `restoreState`; „Zurück zu“ pops the fresh root and
 * navigates again with `restoreState`.
 */
object TabNavigation {

    private fun startId(nav: NavHostController) = nav.graph.findStartDestination().id
    private fun startRoute(nav: NavHostController) = nav.graph.findStartDestination().route

    fun isInStack(nav: NavHostController, route: String): Boolean = runCatching { nav.getBackStackEntry(route) }.isSuccess

    /** The tab the user is in: the newest tab root on the stack other than the start page, else the start page. */
    fun currentTab(nav: NavHostController, tabRoutes: List<String>): String? {
        // The bottom bar is composed before the NavHost has set the graph (first frame): no tab yet.
        val start = runCatching { startRoute(nav) }.getOrNull() ?: return null
        return tabRoutes.filter { it != start }.firstOrNull { isInStack(nav, it) } ?: start
    }

    /** Area route → label of the page the user left there (745). Compose state, so the offer appears at once. */
    private val left = androidx.compose.runtime.mutableStateMapOf<String, String>()

    /** „Zurück zu: …“ label for [tabRoute], or null when nothing is waiting there. */
    fun resumeLabel(tabRoute: String): String? = left[tabRoute]

    /** Called on every navigation: once the user moves on inside an area, its old pages are no longer offered. */
    fun forget(tabRoute: String) { left.remove(tabRoute) }

    /** A tap on a bottom-bar entry. */
    fun select(nav: NavHostController, route: String, tabRoutes: List<String>) {
        if (route == startRoute(nav)) {
            // The start page sits at the bottom of every stack, so it is never "the active tab" by stack membership:
            // leave the current area (its pages saved and offered later) and show the start page.
            rememberLeft(nav, tabRoutes)
            nav.popBackStack(startId(nav), inclusive = false, saveState = true)
            return
        }
        if (isInStack(nav, route)) {
            // Tapping the active tab again: back to its start page.
            nav.popBackStack(route, inclusive = false)
            return
        }
        rememberLeft(nav, tabRoutes)
        switchTo(nav, route)
    }

    /** „Zurück zu: …“ – brings back the pages the user left in [tabRoute] (with their input). */
    fun resume(nav: NavHostController, tabRoute: String) {
        left.remove(tabRoute)
        nav.popBackStack(startId(nav), inclusive = false, saveState = false)
        nav.navigate(tabRoute) { launchSingleTop = true; restoreState = true }
    }

    private fun rememberLeft(nav: NavHostController, tabRoutes: List<String>) {
        val tab = currentTab(nav, tabRoutes) ?: return
        if (tab == startRoute(nav)) return
        val top = nav.currentBackStackEntry?.destination?.route ?: return
        if (top == tab) { left.remove(tab); return }
        left[tab] = labelFor(top)
    }

    /** German page names for the „Zurück zu“ offer; unknown routes get a neutral wording. */
    fun labelFor(route: String): String = when {
        route == "invoices" -> "Rechnungen"
        route.startsWith("invoices/") -> "Rechnung"
        route == "recurring" -> "Wiederkehrende Rechnungen"
        route.startsWith("recurring/") -> "Wiederkehrende Rechnung"
        route == "orders" -> "Aufträge & Lieferungen"
        route.startsWith("orders/") -> "Auftrag"
        route == "offers" -> "Angebote"
        route.startsWith("offers/") -> "Angebot"
        route.endsWith("/history") -> "Kunde"
        route.startsWith("customers/") -> "Kunde"
        route == "products" -> "Artikel & Leistungen"
        route.startsWith("products/") -> "Artikel"
        route == "templates" -> "Vordrucke & Texte"
        route.startsWith("templates/") -> "Vordruck"
        route == "settings" || route == "settings/for-invoice" -> "Firmendaten & Steuer"
        route == "settings/display" -> "Darstellung"
        route.startsWith("settings/basisdaten") -> "Preistabellen & Merkmale"
        route.startsWith("import-invoice") -> "Alte Rechnung importieren"
        route.startsWith("imported/") -> "Importierte Rechnung"
        route == "settings/backup/log" -> "Export-Protokoll"
        route.startsWith("settings/backup") -> "Datensicherung"
        route == "settings/test" -> "Testbereich"
        route == "settings/received" -> "Empfangene E-Rechnungen"
        route.startsWith("settings/received/") -> "E-Rechnung"
        route == "settings/tax-export" -> "Export für Steuerberater"
        route == "settings/pc-export" -> "Kontor am PC"
        route == "settings/number-formats" -> "Nummernformate"
        route == "settings/datev" -> "DATEV-Einstellungen"
        route == "settings/modules" -> "Zusatzbereiche"
        route.startsWith("settings/legal") -> "Rechtliches & Lizenzen"
        route == "belege/statements" -> "Kontoauszüge"
        route == "eingang/kontoauszug" -> "Kontoauszug einlesen"
        route.startsWith("belege/expense") -> "Beleg"
        route.startsWith("belege/statement/") -> "Kontoauszug"
        route == "belege" -> "Belege & Ausgaben"
        route == "zeiten/open" -> "Offene Stunden"
        route.startsWith("zeiten/entry") -> "Zeiteintrag"
        route.startsWith("zeiten/project") -> "Projekt"
        route == "zeiten" -> "Zeiten & Projekte"
        route.startsWith("pakete") -> "Branchenpaket"
        route == "umstieg" -> "Umstieg auf Kontor"
        route.startsWith("umstieg/import") -> "Aus Excel übernehmen"
        route == "geld/offen" -> "Offene Posten"
        route == "contacts-transfer" -> "Kontakte"
        route == "erste-schritte/training" -> "Üben"
        route == "erste-schritte/einrichtung" -> "Einrichten"
        route.startsWith("erste-schritte") -> "Erste Schritte"
        else -> "zuletzt geöffnete Seite"
    }

    /**
     * Opens [routes] inside the area [tabRoute] (used from Start and across areas), keeping whatever that area
     * already holds. 743 (menu B): several routes form a path, e.g. Verkauf → Rechnungen → editor, so "back" from
     * the editor lands on the list, not on the area page. Routes already on the stack are not opened twice.
     */
    fun openInTab(nav: NavHostController, tabRoute: String, vararg routes: String) {
        if (!isInStack(nav, tabRoute)) switchTo(nav, tabRoute)
        routes.forEachIndexed { i, r ->
            val last = i == routes.lastIndex
            if (last || !isInStack(nav, r)) nav.navigate(r)
        }
    }

    /** Leaves the current area (its pages saved) and opens [route] at its start page (745: never restored here). */
    private fun switchTo(nav: NavHostController, route: String) {
        nav.navigate(route) {
            popUpTo(startId(nav)) { saveState = true }
            launchSingleTop = true
        }
    }
}
