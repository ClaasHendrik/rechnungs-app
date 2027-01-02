package de.chc.zeiten

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorMark
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.flow.flowOf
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
 * Found 03.01.2027 (C7): after a restore the number on an open project page can be another project's, and its buttons deleted
 * or closed that one. With the restore mark nothing is written: the pages are dropped, the app starts again and says so.
 * A restore sends no change notice, so the fake's notices are off. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class PageAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val day = LocalDate.of(2026, 12, 1)

    @Before fun setUp() {
        KontorMark.reset()
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> if (m in listOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS)) C.bundle("[]") else null }.install()
        runBlocking {
            kontor.db.projectDao().upsert(Project(id = 7, name = "TEST Dach", createdAt = 1000))
            kontor.db.timeEntryDao().upsert(TimeEntry(id = 8, projectId = 7, date = day, minutes = 60, description = "TEST Latten", createdAt = 1000))
        }
        kontor.mark = "A"
        // The real Kontor sends a notice after a write only (ModuleChanges), the fake also after each read: off here.
        app.database.changes = { flowOf(Unit) }
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app); KontorMark.reset() }

    private fun idle() { repeat(8) { Thread.sleep(50); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String, last: Boolean = false) {
        compose.waitUntil(30_000) { there(t) }
        val all = compose.onAllNodes(hasText(t, substring = true))
        all[if (last) all.fetchSemanticsNodes().size - 1 else 0].let { runCatching { it.performScrollTo() }; it.performClick() }
        idle()
    }

    /** The backup holds another project under number 7, with two entries. */
    private fun restored() = runBlocking {
        kontor.mark = "B"
        kontor.db.projectDao().upsert(Project(id = 7, name = "TEST Keller", createdAt = 500))
        kontor.db.timeEntryDao().upsert(TimeEntry(id = 8, projectId = 7, date = day, minutes = 240, description = "TEST Estrich", createdAt = 500))
        kontor.db.timeEntryDao().upsert(TimeEntry(id = 11, projectId = 7, date = day, minutes = 120, description = "TEST Putz", createdAt = 500))
    }

    private fun openPageThenRestore() {
        tap("TEST Dach"); compose.waitUntil(30_000) { there("TEST Latten") }
        restored(); idle()
        assertEquals("nothing tells the page yet", true, there("TEST Latten") && !there("TEST Keller"))
    }

    /** Nothing written, and after „OK“ the start page shows what Kontor holds now. */
    private fun nothingWrittenAndStartPage() {
        compose.waitUntil(30_000) { there("Sicherung wiederhergestellt") }
        idle()
        runBlocking {
            assertEquals("TEST Keller" to false, kontor.db.projectDao().getById(7)!!.let { it.name to it.isClosed })
            assertEquals(setOf(8L, 11L), kontor.db.timeEntryDao().forProject(7).map { it.id }.toSet())
        }
        tap("OK")
        compose.waitUntil(30_000) { there("TEST Keller") }
        assertEquals(false, there("Projekt löschen") || there("Projekt abschließen"))
    }

    @Test fun deletingDeletesNothing() {
        tap("TEST Dach"); compose.waitUntil(30_000) { there("TEST Latten") }
        tap("Projekt löschen") // the question is open when Kontor restores
        restored(); idle()
        tap("Projekt löschen", last = true)
        nothingWrittenAndStartPage()
    }

    @Test fun closingClosesNothing() {
        openPageThenRestore()
        tap("Projekt abschließen")
        nothingWrittenAndStartPage()
    }
}
