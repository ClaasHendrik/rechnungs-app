package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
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
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorZeitenContract as Z

/**
 * A receipt, time entry, project or order is open in a form and deleted in another place meanwhile: it stays deleted, the page and the input
 * stay. The same for the calls of an app of any version. New records are never refused. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class DeletedMeanwhileTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val receiptGone = "Dieser Beleg wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val entryGone = "Dieser Zeiteintrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    @Before @After fun clear() {
        Unfinished.clearAll(app)
        runBlocking { receipts().forEach { app.database.expenseDao().delete(it.id) }; entries().forEach { app.database.timeEntryDao().delete(it.id) } }
    }

    private fun belege(op: String, build: JSONObject.() -> Unit) = JSONObject(KontorBelegeHandlers.call(app, B.DAO, JSONObject().put("op", op).apply(build).toString(), null)!!.getString(B.KEY_JSON)!!)
    private fun zeiten(op: String, build: JSONObject.() -> Unit) = JSONObject(Z.json(KontorZeitenHandlers.call(app, Z.DAO, JSONObject().put("op", op).apply(build).toString()))!!)
    private fun receipts() = runBlocking { app.database.expenseDao().getAll() }
    private fun entries() = runBlocking { app.database.timeEntryDao().getAll() }
    private fun receipt() = runBlocking { app.database.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Tankstelle", gross = 55.0)).let { app.database.expenseDao().getById(it)!! } }
    private val projectGone = "Dieses Projekt wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val orderGone = "Dieser Auftrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private fun projects() = runBlocking { app.database.projectDao().getAll() }
    private fun orders() = runBlocking { app.orderRepository.getOrderWithLineItems(order)?.order }
    private fun project() = runBlocking { app.database.projectDao().let { d -> d.getById(d.upsert(Project(name = "TEST Dach", notes = "TEST alt")))!! } }
    private var order = 0L
    private fun order() = runBlocking {
        GuideSeed.base(app)
        val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde"))
        order = app.orderRepository.save(Order(customerId = c, notes = "TEST alt"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.5, unit = "RM", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED)))
        app.orderRepository.getOrderWithLineItems(order)!!
    }
    private val keys = de.chc.rechnung.ui.input.ShortcutRegistry()
    /** The order open in a form with something typed, and deleted in another one. */
    private fun orderOpenAndDeleted(typed: Boolean = true) {
        val o = order(); form("order", order, { app.database.orderDao().getById(it)?.isFixed == false }) {
            androidx.compose.runtime.CompositionLocalProvider(de.chc.rechnung.ui.input.LocalShortcuts provides keys) { OrderEditorScreen(order, { done++ }) }
        }
        until { there("TEST alt") }; if (typed) type("Notizen", "TEST neu")
        runBlocking { app.orderRepository.delete(o.order) }
    }
    private fun orderRefused(typed: String = "TEST neu") {
        until { there(orderGone) }; assertTrue(compose.onNodeWithText(orderGone).isDisplayed()); assertEquals("the page stays", 0, done)
        tap("OK"); assertFalse(there(orderGone)); assertTrue("the input stays", there(typed)); assertEquals("deleted stays deleted", null, orders())
        assertEquals("no draft invoice", 0, runBlocking { app.database.invoiceDao().getAll().count { it.notes.startsWith("TEST") } })
    }
    private fun entry() = runBlocking {
        val p = app.database.projectDao().upsert(Project(name = "TEST Dach"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = p, date = LocalDate.of(2026, 12, 1), minutes = 60, billable = false, description = "TEST alt")).let { app.database.timeEntryDao().getById(it)!! }
    }

    private var done = 0; private var visit by mutableStateOf(1)
    private fun form(type: String, id: Long, exists: suspend (Long) -> Boolean, content: @Composable () -> Unit) {
        compose.setContent { RechnungTheme { key(visit) { if (visit > 0) DraftScope(persistAs = type, recordId = id, storeKey = "v$visit", stillEditable = exists, content = content) } } }
        compose.waitForIdle()
    }
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { c() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun type(label: String, t: String) { until { there(label) }; compose.onNode(hasSetTextAction() and hasText(label)).let { it.performScrollTo(); it.performTextReplacement(t) }; compose.waitForIdle() }
    private fun tap(t: String) { compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun notOfferedAfterwards(gone: String) {
        visit = 0; compose.waitForIdle(); visit = 2; until { there(gone) }; assertFalse(there("Weiter bearbeiten"))
    }

    @Test fun receiptForm() {
        val e = receipt(); form("expense", e.id, { BelegeEntry.receiptExists(app, it) }) { ExpenseEditorScreen(e.id) { done++ } }
        type("Notiz (optional)", "TEST neu"); assertFalse(belege(B.EXPENSE_DELETE) { put("id", e.id) }.has("error"))
        repeat(2) {
            tap("Beleg speichern"); until { there(receiptGone) }; assertTrue("can be read where the user is", compose.onNodeWithText(receiptGone).isDisplayed())
            assertEquals(0, done); tap("OK"); assertTrue(there("TEST neu")); assertEquals("deleted stays deleted", 0, receipts().size)
        }
        notOfferedAfterwards("Diesen Beleg gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.")
    }
    @Test fun entryForm() {
        val e = entry(); form("timeentry", e.id, { app.database.timeEntryDao().getById(it) != null }) { TimeEntryEditorScreen(e.id, 0L, { done++ }, {}) }
        type("Was wurde gemacht? (optional)", "TEST neu"); assertFalse(zeiten(Z.ENTRY_DELETE) { put("id", e.id) }.has("error"))
        repeat(2) {
            tap("Speichern"); until { there(entryGone) }
            assertEquals(0, done); assertTrue(there("TEST neu")); assertEquals("deleted stays deleted", 0, entries().size)
        }
        notOfferedAfterwards("Diesen Zeiteintrag gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.")
    }

    @Test fun projectForm() {
        val p = project(); form("project", p.id, { app.database.projectDao().getById(it) != null }) { ProjectEditorScreen(p.id, { done++ }, {}) }
        type("Notiz (intern)", "TEST neu"); val n = projects().size; assertFalse(zeiten(Z.PROJECT_DELETE) { put("id", p.id) }.has("error"))
        repeat(2) {
            tap("Speichern"); until { there(projectGone) }; assertTrue(compose.onNodeWithText(projectGone).isDisplayed())
            assertEquals(0, done); tap("OK"); assertTrue(there("TEST neu")); assertEquals("deleted stays deleted", n - 1, projects().size)
        }
        notOfferedAfterwards("Dieses Projekt gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.")
    }
    @Test fun orderForm() { orderOpenAndDeleted(); repeat(2) { tap("Speichern"); orderRefused() }; visit = 0; compose.waitForIdle(); visit = 2; compose.waitForIdle(); assertFalse(there("Weiter bearbeiten")) }
    @Test fun orderFormNothingTyped() { orderOpenAndDeleted(typed = false); tap("Speichern"); orderRefused("TEST alt") }
    @Test fun orderKeyboard() { orderOpenAndDeleted(); compose.runOnUiThread { assertTrue(keys.dispatch(de.chc.rechnung.ui.input.Shortcut.SAVE)) }; compose.waitForIdle(); orderRefused() }
    @Test fun orderDeliveryNote() { orderOpenAndDeleted(); compose.onNodeWithContentDescription("Lieferschein").performClick(); compose.waitForIdle(); orderRefused() }
    @Test fun orderStep() {
        orderOpenAndDeleted(); compose.onAllNodes(isToggleable()).let { all -> all[all.fetchSemanticsNodes().size - 1] }.let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
        tap("Festschreiben und „Geliefert“"); orderRefused(); assertFalse("no step is shown as set", there("Festgeschrieben"))
    }
    /** Hours from a form whose order is gone: before, Kontor closed. */
    @Test fun orderHours() {
        val before = de.chc.rechnung.Modules.zeiten; de.chc.rechnung.Modules.zeiten = true
        try {
            orderOpenAndDeleted(); val n = projects().size
            repeat(2) { tap("Zeiten erfassen – Projekt anlegen"); orderRefused() }; assertEquals("no project", n, projects().size)
        } finally { de.chc.rechnung.Modules.zeiten = before }
    }
    /** A new order, the same one saved again, and a copy after a cancellation have nothing to do with it. */
    @Test fun ordersThatAreNeverRefused() = runBlocking {
        val o = order(); val r = app.orderRepository
        repeat(2) { assertEquals(o.order.id, r.save(o.order.copy(notes = "TEST neu"), o.lineItems, editing = true)) }
        val form = r.save(o.order.copy(id = 0), o.lineItems, "TEST-Formular"); assertEquals("the save repeated after a lost answer", form, r.save(o.order.copy(id = 0), o.lineItems, "TEST-Formular"))
        r.markStages(o.order.id, bestaetigtAt = LocalDate.of(2026, 12, 1)); val copy = r.cancelAndCopy(o.order.id).newOrderId
        r.getOrderWithLineItems(copy)!!.let { assertEquals(copy, r.save(it.order.copy(notes = "TEST Kopie"), it.lineItems, editing = true)) }
        r.delete(o.order.copy(id = form)); assertTrue("deleted: a new one is a new one", r.save(o.order.copy(id = 0), o.lineItems) > form)
    }

    /** 773: Kontor closed here, as the hours had no project to belong to. */
    @Test fun hoursForADeletedProject() {
        val p = project(); val before = entries().size
        form("timeentry", 0L, { true }) { TimeEntryEditorScreen(0L, p.id, { done++ }, {}) }
        until { there("Nur Dauer") }; tap("Nur Dauer"); type("Dauer", "2"); type("Stundensatz netto *", "50"); type("Was wurde gemacht? (optional)", "TEST neu")
        assertFalse(zeiten(Z.PROJECT_DELETE) { put("id", p.id) }.has("error"))
        tap("Speichern")
        until { there("Dieses Projekt wurde inzwischen gelöscht. Bitte wählen Sie ein anderes Projekt. Ihre Eingaben stehen noch hier.") }
        assertEquals(0, done); assertTrue(there("TEST neu")); assertEquals(before, entries().size)
    }

    /** What the apps up to 771 send: they learn it from Kontor's answer. */
    @Test fun callsOfAnOlderApp() {
        val r = receipt(); belege(B.EXPENSE_DELETE) { put("id", r.id) }
        assertEquals(receiptGone, belege(B.EXPENSE_UPSERT) { put("row", BelegeJson.expense(r)) }.optString("error"))
        assertEquals(receiptGone, belege(B.EXPENSE_SAVE) { put("row", BelegeJson.expense(r)); put("corrections", JSONArray()) }.optString("error"))
        assertEquals(0, receipts().size)
        val e = entry(); zeiten(Z.ENTRY_DELETE) { put("id", e.id) }
        assertEquals(entryGone, zeiten(Z.ENTRY_UPSERT) { put("row", ZeitenJson.entry(e)) }.optString("error"))
        val p = project(); zeiten(Z.PROJECT_DELETE) { put("id", p.id) }; val before = projects()
        assertEquals(projectGone, zeiten(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(p)) }.optString("error")); assertEquals(before, projects())
        // Hours shared out again by the app itself, not a form: the calm message, and a newer app reads them again.
        val other = runBlocking { app.database.timeEntryDao().upsert(e.copy(id = 0)) }
        zeiten(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray(listOf(ZeitenJson.entry(e.copy(id = other, minutes = 20)), ZeitenJson.entry(e), ZeitenJson.entry(e.copy(id = 0))))) }.let {
            assertEquals(Z.NOT_SAVED, it.optString("error")); assertTrue(it.optBoolean(Z.CHANGED))
        }
        assertEquals("all or nothing", listOf(60), entries().map { it.minutes })
    }

    /** Never refused: a new record, a changed one that is there, and the same change sent twice after a lost answer. */
    @Test fun everythingElseIsSaved() = runBlocking {
        val r = receipt(); belege(B.EXPENSE_DELETE) { put("id", r.id) }
        for (op in listOf(B.EXPENSE_UPSERT, B.EXPENSE_SAVE)) assertTrue(belege(op) { put("row", BelegeJson.expense(r.copy(id = 0))); put("corrections", JSONArray()) }.has("ok"))
        val there = receipts().first().copy(note = "TEST neu")
        repeat(2) { for (op in listOf(B.EXPENSE_UPSERT, B.EXPENSE_SAVE)) assertEquals(there.id, belege(op) { put("row", BelegeJson.expense(there)); put("corrections", JSONArray()) }.getLong("ok")) }
        assertEquals(2, receipts().size)
        val e = entry()
        repeat(2) { assertEquals(e.id, zeiten(Z.ENTRY_UPSERT) { put("row", ZeitenJson.entry(e.copy(minutes = 90))) }.getLong("ok")) }
        assertEquals(1, zeiten(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray(listOf(ZeitenJson.entry(e.copy(id = 0))))) }.getJSONArray("ok").length())
        assertEquals(listOf(60, 90), entries().map { it.minutes }.sorted())
        assertEquals(r.id + 3, Belege.saveExpense(app, r.copy(id = 0), null))
        assertEquals(1, Zeiten.saveEntries(app, e.copy(id = 0), listOf("")).size)
        val p = project()
        repeat(2) { assertEquals(p.id, zeiten(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(p.copy(notes = "TEST neu"))) }.getLong("ok")); assertEquals(p.id, Zeiten.saveProject(app, p, p)) }
        assertTrue(zeiten(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(p.copy(id = 0))) }.getLong("ok") > p.id)
        Zeiten.deleteProject(app, p.id); assertTrue(Zeiten.saveProject(app, p.copy(id = 0)) > p.id)
    }
}
