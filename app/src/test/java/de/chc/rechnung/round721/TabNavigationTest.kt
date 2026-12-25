package de.chc.rechnung.round721

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.navigation.TabNavigation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Build 721: "Home is home", tabs reopen where the user left off, re-tap returns to the tab's start page, and
 * editor input survives tab switches until the editor is closed (test findings #1, #8; decisions D-1, D-10).
 */
@RunWith(AndroidJUnit4::class)
class TabNavigationTest {
    @get:Rule val rule = createMainThreadComposeRule()
    private lateinit var nav: NavHostController
    /** Lets the test type into the editor's retained field. */
    private var type: (String) -> Unit = {}
    private var shown = ""

    private fun setUp() {
        rule.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = "home") {
                composable("home") { Text("home") }
                composable("invoices") { Text("invoices") }
                composable("editor") {
                    DraftScope {
                        var text by retain { mutableStateOf("") }
                        type = { text = it }
                        shown = text
                        Text("editor:$text")
                    }
                }
                composable("settings") { Text("settings") }
                composable("backup") { Text("backup") }
            }
        }
        rule.waitForIdle()
    }

    private fun current() = nav.currentDestination?.route
    private fun act(block: () -> Unit) { rule.runOnIdle(block); rule.waitForIdle() }

    private val tabs = listOf("home", "invoices", "settings")
    private fun select(r: String) = TabNavigation.select(nav, r, tabs)

    @Test fun homeAlwaysShowsHome() {
        setUp()
        // Backup opened from Home lives in the Optionen tab; Home then really shows Home (finding #1).
        act { TabNavigation.openInTab(nav, "settings", "backup") }
        assertEquals("backup", current())
        act { select("home") }
        assertEquals("home", current())
        act { select("home") }
        assertEquals("home", current())
        // 745 (option C): the area opens at its start page and offers the page left there.
        act { select("settings") }
        assertEquals("settings", current())
        assertEquals("zuletzt geöffnete Seite", TabNavigation.resumeLabel("settings"))
        act { TabNavigation.resume(nav, "settings") }
        assertEquals("backup", current())
        assertEquals(null, TabNavigation.resumeLabel("settings"))
        // Tapping the active tab again: its start page.
        act { select("settings") }
        assertEquals("settings", current())
    }

    @Test fun draftFromHomeBelongsToInvoicesAndKeepsInput() {
        setUp()
        // Finding #8: draft opened from Home, switch to Optionen, Home → Home (not the editor).
        act { TabNavigation.openInTab(nav, "invoices", "editor") }
        act { type("TEST Entwurf") }
        act { select("settings") }
        act { select("home") }
        assertEquals("home", current())
        // 745: Rechnungen opens at its start page; „Zurück zu“ brings the editor back with what was typed (D-1).
        act { select("invoices") }
        assertEquals("invoices", current())
        act { TabNavigation.resume(nav, "invoices") }
        assertEquals("editor", current())
        assertEquals("TEST Entwurf", shown)
        // Closing the editor drops the draft; a new editor starts empty.
        act { nav.popBackStack() }
        act { nav.navigate("editor") }
        assertEquals("", shown)
    }
}
