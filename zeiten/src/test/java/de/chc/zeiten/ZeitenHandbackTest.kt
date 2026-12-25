package de.chc.zeiten

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * M #41.2 „Daten an Kontor zurückgeben“: projects and hours in the app's old own database go to Kontor; only after
 * Kontor's counts and minutes match is the old database emptied. A wrong answer or none deletes nothing; a retry
 * reuses the batch id. Data from an earlier take-over asks Kontor to make its copy normal again ("moved").
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ZeitenHandbackTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Before fun oldHoursHere() {
        kontor = FakeKontor(app).install()
        runBlocking {
            app.localDatabase.projectDao().upsert(Project(id = 4, name = "TEST Altbau", customerId = 5))
            app.localDatabase.timeEntryDao().upsert(TimeEntry(id = 9, projectId = 4, date = LocalDate.of(2026, 12, 2), minutes = 150, hourlyRateNet = 45.0))
            app.localDatabase.timeEntryDao().upsert(TimeEntry(id = 10, projectId = 4, date = LocalDate.of(2026, 12, 3), minutes = 60, billable = false))
        }
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); ZeitenHandover.forget(app) }

    /** The hand-back runs off the main thread in the app, too. */
    private fun <T> io(f: () -> T): T = runBlocking(kotlinx.coroutines.Dispatchers.IO) { f() }
    private fun answer(projects: Int, entries: Int, minutes: Long) = JSONObject().put("projects", projects).put("entries", entries).put("minutes", minutes)

    @Test fun cardHandsBackAndEmptiesOldDatabase() {
        val batches = mutableListOf<String>()
        kontor.handback = { r ->
            batches += r.getString("batchId"); assertEquals("rows", r.getString("mode"))
            assertEquals(4L, r.getJSONArray("entries").getJSONObject(0).getLong("projectId"))
            answer(r.getJSONArray("projects").length(), r.getJSONArray("entries").length(), 210)
        }
        compose.activityRule.scenario.recreate()
        waitForText("Daten an Kontor zurückgeben")
        waitForText("1 Projekt mit 2 Zeiteinträgen")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Jetzt an Kontor zurückgeben")), useUnmergedTree = true).onLast().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Daten an Kontor zurückgeben", substring = true).fetchSemanticsNodes().isEmpty() }
        assertEquals(0, runBlocking { app.localDatabase.timeEntryDao().getAll().size + app.localDatabase.projectDao().getAll().size })
        assertEquals(1, batches.size)
        assertEquals(null, io { KontorHandback.pending(app) })
    }

    /** 771: the phone is turned while Kontor still takes the data over – the card goes once it is done. */
    @Test fun cardGoesWhenTheScreenWasRebuiltMeanwhile() {
        val asked = java.util.concurrent.CountDownLatch(1)
        val go = java.util.concurrent.CountDownLatch(1)
        kontor.handback = { asked.countDown(); go.await(20, java.util.concurrent.TimeUnit.SECONDS); answer(1, 2, 210) }
        compose.activityRule.scenario.recreate()
        waitForText("Jetzt an Kontor zurückgeben")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Jetzt an Kontor zurückgeben")), useUnmergedTree = true).onLast().performClick()
        compose.waitUntil(10_000) { asked.count == 0L }
        compose.activityRule.scenario.recreate()
        waitForText("Jetzt an Kontor zurückgeben")
        go.countDown()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Daten an Kontor zurückgeben", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun wrongCountsDeleteNothingAndRetryKeepsBatch() {
        val batches = mutableListOf<String>()
        kontor.handback = { r -> batches += r.getString("batchId"); answer(1, 1, 150) }
        val first = runCatching { io { KontorHandback.run(app) } }.exceptionOrNull()
        assert(first is KontorHandback.Mismatch) { "$first" }
        assertEquals(2, runBlocking { app.localDatabase.timeEntryDao().getAll().size })
        kontor.handback = { null } // Kontor does not answer
        assert(runCatching { io { KontorHandback.run(app) } }.exceptionOrNull() is de.chc.rechnung.data.KontorRefused)
        assertEquals(2, runBlocking { app.localDatabase.timeEntryDao().getAll().size })
        kontor.handback = { r -> batches += r.getString("batchId"); answer(1, 2, 210) }
        assertEquals(1, io { KontorHandback.run(app) })
        assertEquals("the same batch id on every retry", 1, batches.distinct().size)
        assertEquals(0, runBlocking { app.localDatabase.timeEntryDao().getAll().size })
    }

    /** Data from an earlier take-over: only the pairing goes over; Kontor answers its whole summary to compare. */
    @Test fun movedDataAsksKontorToRefreshItsCopy() {
        ZeitenHandover.rememberTakeOver(app, 4242L)
        var req: JSONObject? = null
        kontor.handback = { r -> req = r; JSONObject().put("counts", JSONObject().put("projects", 1).put("time_entries", 2)).put("minutes", 210) }
        assertEquals(1, io { KontorHandback.run(app) })
        assertEquals("moved", req!!.getString("mode"))
        assertEquals(4242L, req!!.getLong("tookOverAt"))
        assertEquals(false, req!!.has("projects"))
        assertEquals(0L, ZeitenHandover.tookOverAt(app))
    }

    @Test fun newHoursGoToKontor() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        kontor.handback = { answer(1, 2, 210) }
        KontorHandback.run(app)
        val pid = app.database.projectDao().upsert(Project(name = "TEST Forst"))
        val id = app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 9), minutes = 30))
        assertEquals(listOf("TEST Forst"), kontor.db.projectDao().getAll().map { it.name })
        assertEquals(id, kontor.db.timeEntryDao().getAll().single().id)
        // An update answers the row's id (Room's @Upsert gives -1 there).
        assertEquals(pid, app.database.projectDao().upsert(app.database.projectDao().getById(pid)!!.copy(notes = "TEST")))
        assertEquals("TEST", kontor.db.projectDao().getById(pid)!!.notes)
    }
}
