package de.chc.rechnung.ui.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/**
 * Bottom-bar navigation rules (build 721, Claas 07.12.2026, test findings #1/#8, D-10):
 *  - "Home is home": the start page entry always shows the start page. The screens of the tab the user leaves are
 *    kept, so that tab reopens where the user left off.
 *  - Every other tab reopens where the user left off; tapping the tab that is already active returns to its start page.
 *  - After a fresh app start every tab begins on its start page (nothing is persisted beyond the running app).
 *  - Screens opened from Home belong to their tab ([openInTab]), e.g. a draft invoice to "Rechnungen" – so Home never
 *    "remembers" a sub-screen and nothing typed there is thrown away by tapping Home.
 *
 * Background: the graph is flat with the start page at the bottom of every stack. The usual
 * `popUpTo(start) { saveState = true }; restoreState = true` pattern also maps the saved stack to the start page,
 * so a tap on Home brought back the last sub-screen (or did nothing, e.g. in the backup screen).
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

    /** A tap on a bottom-bar entry. */
    fun select(nav: NavHostController, route: String) {
        if (route == startRoute(nav)) {
            // Keep the current tab's screens (restored when that tab is tapped again), show the start page.
            nav.popBackStack(startId(nav), inclusive = false, saveState = true)
            return
        }
        if (isInStack(nav, route)) {
            // Tapping the active tab again: back to its start page.
            nav.popBackStack(route, inclusive = false)
            return
        }
        switchTo(nav, route)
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

    private fun switchTo(nav: NavHostController, route: String) {
        nav.navigate(route) {
            popUpTo(startId(nav)) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}
