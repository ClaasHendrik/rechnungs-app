package de.chc.rechnung.safety

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Kontor's own form, the same screens as in the Zeiten app. The hours are stored once, whatever happens while the form is open: the order takes a part of the entry, the phone is turned or
 * the page is left while the save is on its way. Always checked with the total of all minutes. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SaveHoursOnceKontorTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private var project = 0L
    private val held = CountDownLatch(1)
    private val answer = CountDownLatch(1)

    @Before fun setUp(): Unit = runBlocking {
        Unfinished.clearAll(app)
        // The database is shared by all tests of a class: the base data only once, a project of its own for each.
        if (app.database.invoiceTemplateDao().getDefault() == null) GuideSeed.base(app)
        val customer = app.database.customerDao().getAll().firstOrNull()?.id ?: GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage",
            quantity = 8.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)))
        project = Zeiten.projectFromOrder(app, order)
        app.orderRepository.markStages(order, bestaetigtAt = day)
    }
    @After fun reset() { answer.countDown(); Unfinished.clearAll(app) }

    /** The next save waits until [release]: another change holds the database. */
    private fun hold() {
        Thread {
            val db = app.database.openHelper.writableDatabase
            db.beginTransaction()
            try { held.countDown(); answer.await(60, TimeUnit.SECONDS) } finally { db.endTransaction() }
        }.start()
        assertTrue(held.await(30, TimeUnit.SECONDS))
    }
    private fun awaitSave() { Thread.sleep(500) }
    private fun release() = answer.countDown()
    private fun record(minutes: Int) = runBlocking { app.database.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = minutes, hourlyRateNet = 45.0)) }
    private fun entries() = runBlocking { app.database.timeEntryDao().forProject(project) }
    private fun projects() = runBlocking { app.database.projectDao().getAll() }
    private fun total() = entries().sumOf { it.minutes }
    private fun match() = runBlocking { Zeiten.applyOrderCover(app, project) }

    // ---- the form as both apps show it: unfinished input is kept, „Zurück“ closes the page
    private var shown by mutableStateOf(true)
    private var visit by mutableIntStateOf(0)
    private var closed = 0
    private var contentSet = false
    private fun open(form: @Composable (() -> Unit) -> Unit, type: String, id: Long) {
        if (contentSet) { visit++; shown = true; compose.waitForIdle(); return }
        contentSet = true
        val leave = { closed++; shown = false }
        compose.setContent { RechnungTheme { if (shown) key(visit) {
            BackHandler { leave() }
            DraftScope(persistAs = type, recordId = id, onBack = leave, storeKey = "visit$visit") { form(leave) }
        } } }
    }
    private fun openEntry(id: Long = 0) = open({ leave -> TimeEntryEditorScreen(id, project, leave, {}) }, "timeentry", id)
    /** Like turning the phone: the page is built anew, what was typed and what is under way stays. */
    private fun turn() { shown = false; compose.waitForIdle(); shown = true; compose.waitForIdle() }

    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(30_000) { there(t) }
    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo()
    private fun save() = compose.onNodeWithText("Speichern").performScrollTo().performClick()
    private fun settle() = repeat(15) { Thread.sleep(100); compose.waitForIdle() }
    private fun typeTwoHours() {
        waitForText("Nur Dauer")
        compose.onNodeWithText("Nur Dauer").performScrollTo().performClick()
        field("Dauer").performTextInput("2")
        field("Stundensatz netto *").performTextReplacement("45")
    }

    /** The form shows 10 h; meanwhile the order takes 8 of them. Only the note is changed: the new length stays. */
    @Test fun aNoteSavedAfterTheSplitKeepsTheTotal() {
        val id = record(600)
        openEntry(id)
        waitForText("Was wurde gemacht? (optional)")
        match()
        field("Was wurde gemacht? (optional)").performTextInput("TEST Notiz")
        save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals("all hours, once", 600, total())
        assertEquals("TEST Notiz", entries().first { it.id == id }.description)
        assertEquals(480, entries().first { it.id == id }.minutes)
    }

    /** The same, but the time itself was changed: nothing is saved, the form says why and shows what is stored now. */
    @Test fun aNewLengthTypedAfterTheSplitIsAskedAgain() {
        val id = record(600)
        openEntry(id)
        waitForText("Dauer")
        match()
        field("Dauer").performTextReplacement("11")
        save()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Die Zeit dieses Eintrags hat sich inzwischen geändert", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("all hours, once", 600, total())
        assertEquals(0, closed)
        field("Dauer").assert(hasText("8:00"))
        // Seen and saved again: now it is what the user wants.
        field("Dauer").performTextReplacement("9")
        save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals("9 h and the 2 h beside them", 660, total())
    }

    @Test fun turnedWhileSavingSavesOnce() {
        openEntry(); typeTwoHours()
        hold(); save(); awaitSave()
        turn()
        compose.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled().performClick()
        release()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        settle()
        assertEquals(120, total())
        assertEquals("the page closes once", 1, closed)
        assertEquals(null, Unfinished.read(app, "timeentry"))
    }

    private fun leftWhileSaving(leave: () -> Unit) {
        openEntry(); typeTwoHours()
        hold(); save(); awaitSave()
        leave()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        // Opened again while the save is still on its way: an empty form, not the same input once more.
        openEntry()
        waitForText("Nur Dauer")
        assertFalse(there("Weiter bearbeiten"))
        release(); settle()
        assertEquals(120, total())
        assertEquals("the new page stays open", 1, closed)
        assertEquals(null, Unfinished.read(app, "timeentry"))
    }
    @Test fun leftWithTheArrowWhileSavingSavesOnce() = leftWhileSaving { compose.onNodeWithContentDescription("Zurück").performClick() }
    @Test fun leftWithTheBackKeyWhileSavingSavesOnce() = leftWhileSaving { compose.waitForIdle(); compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() } }

    @Test fun projectTurnedWhileSavingIsSavedOnce() {
        open({ leave -> ProjectEditorScreen(0, { leave() }, {}) }, "project", 0)
        waitForText("Name des Projekts *")
        field("Name des Projekts *").performTextInput("TEST Neu")
        hold(); save(); awaitSave()
        turn()
        compose.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled()
        release()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        settle()
        assertEquals(1, projects().count { it.name == "TEST Neu" })
        assertEquals(1, closed)
    }
}
