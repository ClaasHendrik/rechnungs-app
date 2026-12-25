package de.chc.zeiten

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.KontorRefused
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.SAVE_HINT
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Claas 19.12.2026: only complete, saved records are stored. A crew entry is one Kontor step (all or none); a refusal
 * or a garbled answer reaches the user as a calm sentence, never as raw technical text; the form says so up front.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AllOrNothingTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app).install()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall() }

    private fun entry(pid: Long) = TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 120, hourlyRateNet = 45.0)

    /** Kontor answers [op] with [answer] instead of running it. */
    private fun kontorAnswers(op: String, answer: String) {
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == op) C.bundle(answer) else real(m, a, e) }
    }

    @Test fun crewEntryIsOneStepAndARefusalIsCalm() = runBlocking {
        val pid = Zeiten.saveProject(app, Project(name = "TEST Dachstuhl", customerId = 5))
        val ops = mutableListOf<String>()
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO) ops += JSONObject(a!!).getString("op"); real(m, a, e) }
        val ids = Zeiten.saveEntries(app, entry(pid), listOf("TEST Ali", "TEST Bea", "TEST Cem"))
        assertEquals(3, ids.size)
        assertEquals(listOf("TEST Ali", "TEST Bea", "TEST Cem"), kontor.db.timeEntryDao().forProject(pid).map { it.worker }.sorted())
        assertEquals(1, ops.count { it == C.ENTRIES_UPSERT_ALL }) // one call for the whole crew …
        assertEquals(0, ops.count { it == C.ENTRY_UPSERT })        // … not one per person
        app.database.call = real

        // Kontor refuses the crew save (connection lost, older Kontor …): nothing is stored, the message is plain German.
        kontorAnswers(C.ENTRIES_UPSERT_ALL, """{"error":"java.lang.IllegalStateException: database is locked"}""")
        try { Zeiten.saveEntries(app, entry(pid), listOf("TEST Dora", "TEST Emil")); fail("should be refused") }
        catch (e: KontorRefused) { assertEquals(C.NOT_SAVED, e.message) }
        assertEquals(3, kontor.db.timeEntryDao().forProject(pid).size)

        // A garbled answer is calm too – no crash.
        kontorAnswers(C.ENTRIES_UPSERT_ALL, "kaputt")
        try { Zeiten.saveEntries(app, entry(pid), listOf("TEST Dora")); fail("should be refused") }
        catch (e: KontorRefused) { assertEquals(C.NOT_SAVED, e.message) }

        // Kontor's own sentences still come through as they are.
        kontorAnswers(C.ENTRIES_UPSERT_ALL, """{"error":"Dieser Eintrag ist schon abgerechnet und kann nicht mehr geändert werden."}""")
        try { Zeiten.saveEntries(app, entry(pid), listOf("TEST Dora")); fail("should be refused") }
        catch (e: KontorRefused) { assertEquals("Dieser Eintrag ist schon abgerechnet und kann nicht mehr geändert werden.", e.message) }

        // The entry form says up front that only complete, saved records are stored.
        compose.setContent { RechnungTheme { ZeitenAppRoot(onExit = {}, start = "new" to 0L) } }
        // Wait for the form itself („Zeit erfassen“ is also the button on the start page, shown for a moment first).
        compose.waitUntil(30_000) { compose.onAllNodesWithText(SAVE_HINT, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(SAVE_HINT, useUnmergedTree = true).performScrollTo().assertExists()
        Unit
    }
}
