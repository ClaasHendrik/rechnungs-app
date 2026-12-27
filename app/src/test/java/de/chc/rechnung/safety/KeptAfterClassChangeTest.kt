package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDate
import java.util.TreeMap

/**
 * An update can change a class, and then one value of kept input can't be read any more. Changes to a stored record are not
 * offered then: without the record as it was loaded they would be stored a second time, or empty its positions. The file stays.
 * New input is offered with a sentence that something is missing. All eight real forms. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeptAfterClassChangeTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val some = "Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder."
    private val positions = "Die Positionen konnten nicht gemerkt werden. Bitte geben Sie sie neu ein."
    @Before @After fun clear() = Unfinished.clearAll(app)

    private var visit by mutableStateOf<Pair<Long, Int>?>(null); private var visits = 0; private var started = false
    private fun open(type: String, id: Long, form: @Composable (Long) -> Unit) {
        visit = id to ++visits
        if (!started) { started = true; compose.setContent { RechnungTheme { visit?.let { (r, n) -> key(n) { DraftScope(persistAs = type, recordId = r, storeKey = "v$n") { form(r) } } } } } }
        compose.waitForIdle()
    }
    private fun leave() { visit = null; compose.waitForIdle() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun asked() = there("Weiter bearbeiten")
    private fun type(label: String, t: String) {
        compose.waitUntil(30_000) { there(label) }
        compose.onAllNodes(hasSetTextAction() and hasText(label))[0].let { runCatching { it.performScrollTo() }; it.performTextReplacement(t) }; compose.waitForIdle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun values(s: Unfinished.Slot) = TreeMap(ObjectInputStream(ByteArrayInputStream(s.payload)).readObject() as Map<String, ByteArray>)
    private fun bytes(v: Any) = ByteArrayOutputStream().also { b -> ObjectOutputStream(b).use { it.writeObject(v) } }.toByteArray()
    private fun name(key: String) = key.substringBeforeLast(':').substringAfterLast('.')
    /** The slot as an app wrote it whose class of the value [field] was another one. */
    private fun older(s: Unfinished.Slot, field: String, change: (TreeMap<String, ByteArray>) -> Unit = {}): Unfinished.Slot {
        val v = values(s); val k = v.keys.single { name(it) == field }; v[k] = v.getValue(k).copyOf(v.getValue(k).size - 1); change(v)
        return Unfinished.Slot(s.type, s.recordId, s.savedAt, bytes(v))
    }

    private fun stored(type: String, id: Long, label: String, form: @Composable (Long) -> Unit) {
        open(type, id, form); type(label, "TEST geändert"); leave()
        val s = Unfinished.list(app, type, id).single()
        assertEquals("whole: offered", 1, Unfinished.offered(app, type, id).size)
        val wrong = values(s).keys.map(::name).filter { f ->
            Unfinished.clearAll(app); Unfinished.write(app, older(s, f))
            Unfinished.offered(app, type, id).isNotEmpty() || Unfinished.list(app, type, id).size != 1
        }
        assertEquals("$type: offered without …, or gone from the disk", emptyList<String>(), wrong)
        // The page itself: it opens the stored record, no question. What is typed now does not replace the old file.
        open(type, id, form); compose.waitUntil(30_000) { asked() || there(label) }; assertTrue(!asked())
        type(label, "TEST neuer"); leave()
        assertEquals("both are on the disk", 2, Unfinished.list(app, type, id).size); assertEquals(1, Unfinished.offered(app, type, id).size)
        open(type, id, form); compose.waitUntil(30_000) { asked() }
    }
    private fun customer() = runBlocking { GuideSeed.base(app); app.database.customerDao().upsert(Customer(name = "TEST Kunde")) }

    @Test fun receipt() = stored("expense", runBlocking { app.database.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Tankstelle", gross = 55.0)) }, "Lieferant / Geschäft") { ExpenseEditorScreen(it) {} }
    @Test fun project() = stored("project", runBlocking { app.database.projectDao().upsert(Project(name = "TEST Dach")) }, "Name des Projekts *") { ProjectEditorScreen(it, onDone = {}, onNewCustomer = {}) }
    @Test fun timeEntry() = stored("timeentry", runBlocking { val p = app.database.projectDao().upsert(Project(name = "TEST Dach")); app.database.timeEntryDao().upsert(TimeEntry(projectId = p, date = LocalDate.of(2026, 12, 1), minutes = 60)) },
        "Was wurde gemacht? (optional)") { TimeEntryEditorScreen(it, 0L, {}, {}) }
    @Test fun order() = stored("order", runBlocking { app.orderRepository.save(Order(customerId = customer()), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "RM", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED))) },
        "Notizen") { OrderEditorScreen(it, {}) }
    @Test fun offer() = stored("offer", runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(customer()), listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "RM", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED))) },
        "Beschreibung") { OfferEditorScreen(it, {}, {}, {}) }
    @Test fun invoice() = stored("invoice", runBlocking { GuideSeed.draft(app, customer(), 2.0) }, "Beschreibung") { InvoiceEditorScreen(it, onDone = {}, onPreview = {}) }
    @Test fun customerForm() = stored("customer", customer(), "Name") { CustomerEditorScreen(it, onDone = {}) }
    @Test fun product() = stored("product", runBlocking { GuideSeed.base(app); app.database.productDao().upsert(Product(name = "TEST Buche", unit = "RM", defaultUnitPriceNet = 80.0)) }, "Bezeichnung") { ProductEditorScreen(it) {} }

    /** New input: offered and said. But without its positions it says just that, and without its identity it is not offered. */
    private fun new(type: String, label: String, form: @Composable (Long) -> Unit) {
        customer(); open(type, 0L, form); compose.waitUntil(30_000) { there("Frei") }
        compose.onAllNodes(hasText("Frei"))[0].let { runCatching { it.performScrollTo() }; it.performClick() }
        type("Beschreibung", "TEST Position"); type(label, "TEST Notiz"); leave()
        val s = Unfinished.list(app, type, 0).single()
        fun offered(x: Unfinished.Slot): Boolean { Unfinished.clearAll(app); Unfinished.write(app, x); return Unfinished.offered(app, type, 0).isNotEmpty() }
        val not = values(s).keys.map(::name).filter { !offered(older(s, it)) }.toSet()
        assertEquals(setOf("savedId", "loaded", "draftLoaded") + when (type) { "invoice" -> setOf("deductions", "invoiceKind"); "offer" -> setOf("current"); else -> emptySet() }, not)
        // Saved once and typed on in the same form: the record is stored, although the form was opened for a new one.
        assertTrue("a stored one without its positions", !offered(older(s, "lines") { v -> v[v.keys.single { name(it) == "savedId" }] = bytes(arrayOf<Any?>("S", 5L)) }))
        for ((field, text, other) in listOf(Triple("lines", positions, some), Triple("notes", some, positions))) {
            assertTrue(offered(older(s, field))); open(type, 0L, form); compose.waitUntil(30_000) { asked() }
            assertTrue("$field: $text", there(text) && !there(other)); leave()
        }
    }
    @Test fun newOrder() = new("order", "Notizen") { OrderEditorScreen(it, {}) }
    @Test fun newOffer() = new("offer", "Beschreibung") { OfferEditorScreen(it, {}, {}, {}) }
    @Test fun newInvoice() = new("invoice", "Notizen (intern, nicht gedruckt)") { InvoiceEditorScreen(it, onDone = {}, onPreview = {}) }
}
