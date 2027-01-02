package de.chc.zeiten

import androidx.compose.ui.test.hasContentDescription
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
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.KontorMark
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.File
import java.time.LocalDate

/**
 * Rehearsal 772 → today in the Zeiten app (C7, 03.01.2027). The files in resources/kept772 were written by the code of 772
 * (f1345bd3) with the input below; stored.json is what 772 itself stored for it. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class KeptFrom772Test {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val day = LocalDate.of(2026, 12, 1)
    private var customerName = "TEST Anna"
    private val slots = listOf("project.7.bin", "project.new-1798899790108.bin", "timeentry.8.bin", "timeentry.new-1798899792011.bin")

    @Before fun setUp() {
        KontorMark.reset()
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> when (m) {
            C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", customerName, "TEST-Dorf", "TEST-Weg", "1", "12345"))))
            in listOf(C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS) -> C.bundle("[]")
            else -> null } }.install()
        runBlocking {
            kontor.db.projectDao().upsert(Project(id = 7, name = "TEST Dach", createdAt = 1_000))
            kontor.db.timeEntryDao().upsert(TimeEntry(id = 8, projectId = 7, date = day, minutes = 60, description = "TEST Latten", createdAt = 1_000))
        }
        val dir = File(app.filesDir, "unfinished").apply { mkdirs() }
        slots.forEach { n -> File(dir, n).writeBytes(javaClass.classLoader!!.getResourceAsStream("kept772/$n")!!.readBytes()) }
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app); KontorMark.reset() }

    private fun idle() { repeat(8) { Thread.sleep(40); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String, last: Boolean = false) {
        compose.waitUntil(30_000) { there(t) }
        val all = compose.onAllNodes(hasText(t, substring = true))
        val n = all[if (last) all.fetchSemanticsNodes().size - 1 else 0]
        runCatching { n.performScrollTo() }; n.performClick(); idle()
    }
    private fun start() { compose.activityRule.scenario.recreate(); idle() }
    private fun editProject(name: String) {
        tap(name); compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Projekt bearbeiten")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Projekt bearbeiten")).performClick(); idle()
    }
    private fun goOnAndSave() { tap("Weiter bearbeiten"); compose.waitUntil(30_000) { there("Speichern") }; tap("Speichern", last = true) }
    private fun asked() = there("Inzwischen geändert")
    private fun answer(mine: Boolean) {
        val choice = if (mine) "Ihre Eingabe:" else "Gespeichert:"
        val count = compose.onAllNodes(hasText(choice, substring = true)).fetchSemanticsNodes().size
        for (i in 0 until count) { compose.onAllNodes(hasText(choice, substring = true))[i].performScrollTo().performClick(); idle() }
        tap("Speichern", last = true)
    }
    private fun saved(type: String, record: Long) { compose.waitUntil(30_000) { idle(); asked() || Unfinished.list(app, type, record).isEmpty() } }

    private fun project(id: Long) = runBlocking { kontor.db.projectDao().getById(id)!! }
    private fun entry(id: Long) = runBlocking { kontor.db.timeEntryDao().getById(id)!! }

    private fun row(table: String, id: Long): JSONObject {
        val rows = JSONObject(javaClass.classLoader!!.getResourceAsStream("kept772/stored.json")!!.readBytes().decodeToString()).getJSONArray(table)
        return (0 until rows.length()).map { rows.getJSONObject(it) }.single { it.getString("id") == "$id" }
    }
    private fun String.orNull() = takeIf { it != "NULL" }
    private fun assertProjectAs772(id: Long, wanted: Long) {
        val w = row("projects", wanted); val p = project(id)
        assertEquals(listOf(w.getString("name"), w.getString("customerId").orNull(), w.getString("notes"), w.getString("siteAddressEnabled")),
            listOf(p.name, p.customerId?.toString(), p.notes, if (p.siteAddressEnabled) "1" else "0"))
    }
    private fun assertEntryAs772(e: TimeEntry, wanted: Long) {
        val w = row("time_entries", wanted)
        assertEquals(listOf(w.getString("projectId"), w.getString("date"), w.getString("startMinute"), w.getString("endMinute"), w.getString("breakMinutes"),
            w.getString("minutes"), w.getString("worker"), w.getString("activity"), w.getString("hourlyRateNet").toDouble().toString(), w.getString("taxRateType"),
            w.getString("billable"), w.getString("description")),
            listOf("${e.projectId}", "${e.date.toEpochDay()}", e.startMinute?.toString() ?: "NULL", e.endMinute?.toString() ?: "NULL", "${e.breakMinutes}",
            "${e.minutes}", e.worker, e.activity, "${e.hourlyRateNet}", e.taxRateType.name, if (e.billable) "1" else "0", e.description))
    }

    @Test fun changedProject() {
        start(); editProject("TEST Dach"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave(); saved("project", 7)
        assertEquals("nothing changed elsewhere, nothing asked", false, asked())
        assertProjectAs772(7, 7)
    }

    @Test fun changedProjectAfterAChangeInKontor() {
        runBlocking { kontor.db.projectDao().upsert(project(7).copy(name = "TEST von dort", customerId = 5)) }
        start(); editProject("TEST von dort"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave()
        compose.waitUntil(30_000) { asked() }
        assertEquals(true, there("Ihre Eingabe: TEST Dach Nord"))
        answer(mine = true); saved("project", 7)
        project(7).let { assertEquals(Triple("TEST Dach Nord", 5L, "TEST Gerüst steht"), Triple(it.name, it.customerId, it.notes)) }
    }

    @Test fun newProject() {
        start(); tap("Neues Projekt"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave(); saved("project", 0)
        assertEquals(false, asked())
        assertProjectAs772(runBlocking { listOf(8L, 9L).first { kontor.db.projectDao().getById(it) != null } }, 8)
    }

    /**
     * Input kept by 772 carries no restore mark, so nobody can know it is older than a restore (as before 773): customer
     * number 5 is someone else by then. The kept new project takes them; the form shows the name before saving.
     */
    @Test fun aKeptNewProjectTakesWhoeverHasTheCustomerNumberNow() {
        customerName = "TEST Berta"
        start(); tap("Neues Projekt"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; tap("Weiter bearbeiten")
        compose.waitUntil(30_000) { there("TEST Berta") }
        assertEquals(false, there("TEST Anna"))
        tap("Speichern", last = true); saved("project", 0)
        assertEquals(5L, project(8).customerId)
    }

    /** The same kept input as if this version had written it under Kontor's mark [mark]. */
    private fun keptUnder(mark: String, type: String, record: Long) {
        val slot = Unfinished.list(app, type, record).single()
        @Suppress("UNCHECKED_CAST")
        val values = ObjectInputStream(slot.payload.inputStream()).use { it.readObject() } as java.util.TreeMap<String, ByteArray>
        values["\u0000mark"] = serialized(mark)
        Unfinished.remove(app, slot)
        Unfinished.write(app, Unfinished.Slot(type, record, slot.savedAt, serialized(values)))
    }
    private fun serialized(v: Any) = ByteArrayOutputStream().also { o -> ObjectOutputStream(o).use { it.writeObject(v) } }.toByteArray()

    private fun newProjects() = runBlocking { listOf(8L, 9L).mapNotNull { kontor.db.projectDao().getById(it) } }

    @Test fun keptUnderTheSameMarkKeepsItsCustomer() {
        keptUnder("A", "project", 0); kontor.mark = "A"
        start(); tap("Neues Projekt"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        assertEquals(false, there("In Kontor wurde inzwischen"))
        goOnAndSave(); saved("project", 0)
        assertEquals(listOf<Long?>(5L), newProjects().map { it.customerId })
    }

    @Test fun aKeptNewProjectFromBeforeARestoreComesWithoutItsCustomer() {
        keptUnder("A", "project", 0); kontor.mark = "B"; customerName = "TEST Berta"
        start(); tap("Neues Projekt"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        assertEquals(true, there("In Kontor wurde inzwischen eine Sicherung wiederhergestellt"))
        tap("Weiter bearbeiten"); compose.waitUntil(30_000) { there("Speichern") }
        assertEquals(false, there("TEST Berta"))
        tap("Speichern", last = true); saved("project", 0)
        assertEquals(listOf<Long?>(null), newProjects().map { it.customerId })
    }

    @Test fun aKeptChangeFromBeforeARestoreTakesTheCustomerKontorHas() {
        runBlocking { kontor.db.projectDao().upsert(project(7).copy(customerId = 5)) }
        keptUnder("A", "project", 7); kontor.mark = "B"
        start(); editProject("TEST Dach"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave(); saved("project", 7)
        assertEquals(false, asked())
        assertEquals(5L, project(7).customerId)
    }

    @Test fun aKeptNewEntryFromBeforeARestoreComesWithoutItsProject() {
        keptUnder("A", "timeentry", 0); kontor.mark = "B"
        // From the start screen, so no page hands the form a project.
        start(); compose.waitUntil(30_000) { there("TEST Dach") }
        compose.onNode(hasContentDescription("Zeit erfassen")).performClick(); compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        assertEquals(true, there("In Kontor wurde inzwischen eine Sicherung wiederhergestellt"))
        tap("Weiter bearbeiten"); compose.waitUntil(30_000) { there("TEST Dachrinne") }
        tap("Speichern", last = true); idle()
        assertEquals("not saved: the project has to be chosen again", 1, runBlocking { kontor.db.timeEntryDao().forProject(7) }.size)
        assertEquals(1, Unfinished.list(app, "timeentry", 0).size)
    }

    /** Kontor restored: the numbers 7 and 8 are other records now (Zeiten keeps its unfinished input through that). */
    private fun otherRecords() = runBlocking {
        kontor.db.projectDao().upsert(project(7).copy(name = "TEST Anderes", createdAt = 2_000))
        kontor.db.timeEntryDao().upsert(entry(8).copy(description = "TEST Fremd", createdAt = 2_000))
    }

    @Test fun changedProjectIsNotOfferedForAnotherProjectWithTheNumber() {
        otherRecords()
        start(); editProject("TEST Anderes"); compose.waitUntil(30_000) { there("Speichern") }
        assertEquals(false, there("Weiter bearbeiten"))
        assertEquals("kept, only not offered", 1, Unfinished.list(app, "project", 7).size)
    }

    @Test fun changedEntryIsNotOfferedForAnotherEntryWithTheNumber() {
        otherRecords()
        start(); tap("TEST Anderes"); tap("TEST Fremd"); compose.waitUntil(30_000) { there("Speichern") }
        assertEquals(false, there("Weiter bearbeiten"))
        assertEquals("kept, only not offered", 1, Unfinished.list(app, "timeentry", 8).size)
    }

    @Test fun aKeptNewEntryDoesNotMoveToAnotherProjectWithTheNumber() {
        otherRecords()
        start(); tap("TEST Anderes"); tap("Zeit erfassen"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; tap("Weiter bearbeiten")
        compose.waitUntil(30_000) { there("TEST Dachrinne") }
        tap("Speichern", last = true); idle()
        assertEquals("not saved: the project has to be chosen again", 1, runBlocking { kontor.db.timeEntryDao().forProject(7) }.size)
        assertEquals(1, Unfinished.list(app, "timeentry", 0).size)
    }

    @Test fun changedEntry() {
        start(); tap("TEST Dach"); tap("TEST Latten"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave(); saved("timeentry", 8)
        assertEquals("nothing changed elsewhere, nothing asked", false, asked())
        assertEntryAs772(entry(8), 8)
    }

    @Test fun changedEntryAfterAChangeInKontor() {
        runBlocking { kontor.db.timeEntryDao().upsert(entry(8).copy(description = "TEST von dort", date = day.plusDays(1))) }
        start(); tap("TEST Dach"); tap("TEST von dort"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave()
        compose.waitUntil(30_000) { asked() }
        assertEquals(true, there("Ihre Eingabe: TEST Latten und Folie"))
        answer(mine = false); saved("timeentry", 8)
        entry(8).let { assertEquals(listOf("TEST von dort", "${day.plusDays(1)}", "150", "45.0"), listOf(it.description, "${it.date}", "${it.minutes}", "${it.hourlyRateNet}")) }
    }

    @Test fun newEntry() {
        start(); tap("TEST Dach"); tap("Zeit erfassen"); compose.waitUntil(30_000) { there("Weiter bearbeiten") }; goOnAndSave(); saved("timeentry", 0)
        assertEquals(false, asked())
        val added = runBlocking { kontor.db.timeEntryDao().forProject(7) }.single { it.id != 8L }
        assertEntryAs772(added, 9)
    }
}
