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
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Finding of 03.01.2027 (C7): a form stays open in the Zeiten app while Kontor restores a backup in which the same number belongs
 * to another project or entry. The kept file on disk is guarded by the record's creation time, the open form is not: saving writes
 * what was typed into the other record. These tests say what happens today; when it is mended, turn them round. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class OpenFormAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val day = LocalDate.of(2026, 12, 1)
    private val project = Project(id = 7, name = "TEST Dach", createdAt = 1000)
    private val entry = TimeEntry(id = 8, projectId = 7, date = day, minutes = 60, billable = false, description = "TEST Latten", createdAt = 1000)

    @Before fun setUp() {
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> if (m in listOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS)) C.bundle("[]") else null }.install()
        store(project, entry); compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app) }

    private fun store(p: Project, e: TimeEntry?) = runBlocking { kontor.db.projectDao().upsert(p); e?.let { kontor.db.timeEntryDao().upsert(it) } }
    private fun idle() { repeat(8) { Thread.sleep(50); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { compose.waitUntil(30_000) { there(t) }; compose.onAllNodesWithText(t, substring = true)[0].let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun type(label: String, t: String) { compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun wait(t: String) { compose.waitUntil(30_000) { there(t) }; idle() }
    private fun save() { compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performScrollTo().performClick() }; idle() }
    private fun entries() = runBlocking { listOf(7L, 9L).flatMap { kontor.db.timeEntryDao().forProject(it) } }

    @Test fun aNoteTypedForOneProjectLandsOnTheOther() {
        tap("TEST Dach"); compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Projekt bearbeiten")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Projekt bearbeiten")).performClick(); wait("Name des Projekts *")
        type("Notiz (intern)", "TEST Schlüssel beim Nachbarn")
        store(project.copy(name = "TEST Keller", createdAt = 500), null)
        save()
        assertEquals(false, there("Inzwischen geändert"))
        runBlocking { kontor.db.projectDao().getById(7)!! }.let { assertEquals("TEST Keller" to "TEST Schlüssel beim Nachbarn", it.name to it.notes) }
    }

    @Test fun hoursTypedForOneEntryLandOnTheOther() {
        tap("TEST Dach"); tap("TEST Latten"); wait("Was wurde gemacht?")
        type("Dauer", "3")
        store(project, entry.copy(description = "TEST Putz", createdAt = 500))
        save()
        assertEquals(false, there("Inzwischen geändert"))
        runBlocking { kontor.db.timeEntryDao().getById(8)!! }.let { assertEquals("TEST Putz" to 180, it.description to it.minutes) }
    }

    @Test fun aNewEntryLandsOnTheProjectThatNowHasTheNumber() {
        tap("TEST Dach"); tap("Zeit erfassen"); wait("Was wurde gemacht?")
        tap("Nur Dauer"); type("Dauer", "3"); type("Was wurde gemacht? (optional)", "TEST Dachrinne"); type("Stundensatz netto *", "48,00")
        store(project.copy(name = "TEST Keller", createdAt = 500), entry.copy(description = "TEST Putz", createdAt = 500))
        save()
        val added = entries().single { it.description == "TEST Dachrinne" }
        assertEquals(7L, added.projectId)
        assertEquals("TEST Keller", runBlocking { kontor.db.projectDao().getById(added.projectId)!! }.name)
    }
}
