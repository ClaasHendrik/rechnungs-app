package de.chc.zeiten

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The counterpart in Kontor is OnlyTheNewProjectKontorTest: a time entry never picks a project the user has not just made for it. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OnlyTheNewProjectTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    @Before fun setUp() {
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> if (m in listOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS)) C.bundle("[]") else null }.install()
        runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach")); kontor.db.projectDao().upsert(Project(name = "TEST Keller")) }
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app) }

    private fun there(t: String) = compose.onAllNodesWithText(t, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(30_000) { there(t) }
    private fun tap(t: String) { waitForText(t); compose.onAllNodesWithText(t, useUnmergedTree = true)[0].let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun type(label: String, t: String) { waitForText(label); compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun back() { compose.onNode(hasContentDescription("Zurück")).performClick(); compose.waitForIdle() }
    private fun settle() = repeat(10) { Thread.sleep(50); compose.waitForIdle() }
    private fun noProject() { settle(); assertTrue("a project was selected by itself", there("Projekt auswählen")) }

    @Test fun aContinuedEntryWithoutAProjectStaysWithout() {
        tap("Zeit erfassen"); type("Was wurde gemacht? (optional)", "TEST Latten"); noProject(); back()
        tap("Zeit erfassen"); tap("Weiter bearbeiten"); waitForText("TEST Latten"); noProject()
    }

    @Test fun onlyTheProjectMadeFromTheFormIsSelected() {
        tap("Zeit erfassen"); waitForText("Projekt auswählen")
        tap("Projekt auswählen"); tap("+ Neues Projekt"); waitForText("Name des Projekts *"); back(); noProject()
        // Made somewhere else while the form is open: not this form's.
        runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Anderswo")) }
        KontorConnection.retry(); noProject()
        tap("Projekt auswählen"); tap("+ Neues Projekt"); type("Name des Projekts *", "TEST Carport"); tap("Speichern")
        compose.waitUntil(30_000) { !there("Name des Projekts *") }
        settle(); if (!there("Projekt *")) back() // the app shows the new project first
        waitForText("Projekt *"); settle(); assertTrue("the new one is selected", there("TEST Carport") && !there("Projekt auswählen"))
    }
}
