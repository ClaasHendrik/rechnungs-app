package de.chc.rechnung.safety

import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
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
import de.chc.rechnung.verbund.KontorTermineHandlers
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
import de.chc.verbund.KontorTermineContract as T

/**
 * An order is open in Kontor and Termine reports it delivered meanwhile: it can't change any more. Kontor says so, the page and
 * the input stay, and what is stored stays as it is. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OrderFixedBreakTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val rest = " und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val delivered = "Der Auftrag wurde inzwischen als geliefert gemeldet$rest"
    @Before @After fun clear() = Unfinished.clearAll(app)

    private val keys = de.chc.rechnung.ui.input.ShortcutRegistry()
    private var order = 0L; private var done = 0; private var visit by mutableStateOf(1)
    private val day = LocalDate.of(2026, 12, 20)
    private fun stored() = runBlocking { app.orderRepository.getOrderWithLineItems(order)!! }
    private var price = 80.1234; private var qty = 2.5; private var text = "TEST Buche"; private var noteText = "TEST alt"; private var attributes = ""
    private fun seed() = runBlocking {
        GuideSeed.base(app)
        val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde"))
        order = app.orderRepository.save(Order(customerId = c, notes = noteText, deliveryAddressEnabled = true, deliveryName = " TEST Hof ", deliveryStreet = "Testweg", deliveryPostalCode = "24937", deliveryCity = "TEST"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = text, quantity = qty, unit = "RM", unitPriceNet = price, attributeValuesJson = attributes, taxRateType = TaxRateType.REDUCED)))
    }
    private fun open() {
        seed()
        compose.setContent { RechnungTheme { androidx.compose.runtime.CompositionLocalProvider(de.chc.rechnung.ui.input.LocalShortcuts provides keys) { key(visit) { if (visit > 0) DraftScope(persistAs = "order", recordId = order, storeKey = "v$visit",
            stillEditable = { app.database.orderDao().getById(it)?.isFixed == false }) { OrderEditorScreen(order, { done++ }) } } } } }
        until { there("Notizen") }
    }
    /** What the Termine app does. */
    private fun termineDelivers() = runBlocking {
        val o = stored().order
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST", date = "$day", customerId = o.customerId, orderId = order)))), T::termin).value!!
        KontorTermineHandlers.call(app, T.DONE, T.doneJson(T.Done(t.id, true, "$day", orderDelivered = true)))
        assertEquals(day, stored().order.geliefertAt)
    }
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { c() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun note(t: String) { compose.onNode(hasSetTextAction() and hasText("Notizen")).let { it.performScrollTo(); it.performTextReplacement(t) }; compose.waitForIdle() }
    private fun tap(t: String) { compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun refused() {
        until { there(delivered) }
        assertEquals("the page stays", 0, done)
        tap("OK"); assertFalse(there(delivered)); assertTrue("the input stays", there("TEST neu"))
        stored().let { assertEquals("TEST alt", it.order.notes); assertEquals(2.5, it.lineItems.single().quantity, 0.0); assertEquals(day, it.order.geliefertAt); assertEquals(day, it.order.bestaetigtAt) }
    }

    /** Nothing typed: no refusal, whatever is stored. */
    private fun untouched(what: String) { open(); termineDelivers(); tap("Speichern"); compose.waitUntil(8_000) { done == 1 || there(delivered) }; println("ZZ untouched, $what: ${if (done == 1) "closed, nothing said" else "REFUSED WITHOUT A CHANGE"}") }
    @Test fun price6() { price = 84.112149; untouched("price 84.112149") }
    @Test fun quantity3() { qty = 0.333; untouched("quantity 0.333") }
    @Test fun quantityLong() { qty = 2.0 / 3; untouched("quantity 2/3") }
    @Test fun quantityBig() { qty = 12345.75; price = 0.0; untouched("quantity 12345.75, price 0") }
    @Test fun texts() { text = "  TEST Buche\nzweite Zeile  "; noteText = "TEST\n\n Zeile "; untouched("spaces and line breaks") }
    @Test fun attributes() { attributes = """{"9":{"type":"text","value":"b"},"1":{"value":3,"type":"number"}}"""; untouched("attributes in another order") }
    @Test fun emptyAttributes() { attributes = "{}"; untouched("empty attributes") }
    /** An older form, nothing typed, a step tapped: what happens to the date Termine reported? */
    @Test fun stepInAnOlderForm() {
        open(); val n0 = runBlocking { app.database.invoiceDao().getAll().size }; termineDelivers(); println("ZZ drafts before $n0, after the report ${runBlocking { app.database.invoiceDao().getAll().size }}"); val before = stored().order
        compose.onAllNodes(isToggleable()).let { all -> all[all.fetchSemanticsNodes().size - 1] }.let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
        tap("Festschreiben und „Geliefert“"); Thread.sleep(500); compose.waitForIdle()
        val o = stored().order; println("ZZ delivery note date would be ${runBlocking { de.chc.rechnung.print.DeliveryNotePdfRenderer.load(app, order) }?.deliveryDate}")
        fun inv() = runBlocking { app.database.invoiceDao().getAll().map { "${it.id} ${it.status} order ${it.id == o.invoiceId} dated ${it.invoiceDate} service ${it.performanceDate}" } }
        println("ZZ invoices ${inv()}")
        println("ZZ step in an older form: confirmed ${before.bestaetigtAt} -> ${o.bestaetigtAt}, delivered ${before.geliefertAt} -> ${o.geliefertAt}, invoices ${runBlocking { app.database.invoiceDao().getAll().size }}, today ${LocalDate.now()}")
    }
    /** Left with „Zurück“ after the refusal: what is said, what is kept? */
    @Test fun leftAfterTheRefusal() {
        open(); note("TEST neu"); termineDelivers(); tap("Speichern"); until { there(delivered) }; tap("OK")
        compose.onNodeWithContentDescription("Zurück").performClick(); compose.waitForIdle(); visit = 0; compose.waitForIdle()
        println("ZZ left: done $done, toast ${org.robolectric.shadows.ShadowToast.getTextOfLatestToast()}, on disk ${Unfinished.list(app, "order", order).size}, note ${stored().order.notes}")
    }
    private fun key() { compose.runOnUiThread { assertTrue(keys.dispatch(de.chc.rechnung.ui.input.Shortcut.SAVE)) }; compose.waitForIdle() }
    @Test fun keyboard() {
        open(); note("TEST neu"); termineDelivers(); key(); refused(); key(); refused()
        assertFalse("nobody says saved", org.robolectric.shadows.ShadowToast.getTextOfLatestToast().orEmpty().contains("gespeichert"))
    }
    @Test fun twoTapsAtOnce() { open(); note("TEST neu"); termineDelivers()
        val b = compose.onNodeWithText("Speichern"); b.performScrollTo(); val a = b.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        compose.runOnUiThread { a(); a() }; refused() }
    /** Each thing the form can change, alone: refused. The same content: accepted. */
    @Test fun eachFieldAlone(): Unit = runBlocking {
        seed(); val o = stored(); val c2 = app.database.customerDao().upsert(Customer(name = "TEST Zwei"))
        val two = o.lineItems + o.lineItems.single().copy(id = 0, description = "TEST Fichte")
        app.orderRepository.save(o.order, two); val l = stored().lineItems; val x = l[0]
        app.orderRepository.markStages(order, bestaetigtAt = day)
        val was = stored()
        fun ask(what: String, change: Boolean, order: Order, lines: List<OrderLineItem>) = runBlocking {
            val r = runCatching { app.orderRepository.save(order, lines, editing = true) }
            assertEquals(what, change, r.exceptionOrNull() is de.chc.rechnung.domain.OrderRepository.FixedMeanwhile); assertEquals(what, was, stored())
        }
        val q = o.order
        for ((n, v) in mapOf("customer" to q.copy(customerId = c2), "date" to q.copy(orderDate = q.orderDate.plusDays(1)), "notes" to q.copy(notes = "x"), "address off" to q.copy(deliveryAddressEnabled = false),
            "name" to q.copy(deliveryName = "x"), "street" to q.copy(deliveryStreet = "x"), "number" to q.copy(deliveryHouseNumber = "x"), "code" to q.copy(deliveryPostalCode = "x"), "city" to q.copy(deliveryCity = "x"))) ask(n, true, v, l)
        for ((n, v) in mapOf("text" to x.copy(description = "x"), "quantity" to x.copy(quantity = 9.0), "unit" to x.copy(unit = "x"), "price" to x.copy(unitPriceNet = 9.0), "tax" to x.copy(taxRateType = TaxRateType.STANDARD),
            "attribute" to x.copy(attributeValuesJson = """{"9":{"type":"text","value":"b"}}"""))) ask(n, true, q, listOf(v, l[1]))
        ask("order of positions", true, q, l.reversed()); ask("one removed", true, q, l.take(1)); ask("same", false, q, l); ask("same, as the form builds it", false, q.copy(bestaetigtAt = null, invoiceId = null), l.mapIndexed { i, y -> y.copy(id = 0, orderId = 0, position = i, attributeValuesJson = "{}") })
        println("ZZ each field alone ok")
    }
    /** Deleted in Kontor while another form of it is open, then that form is saved. This and the project below: green until 479445d5, red since c9fe85e8, which refuses it. */
    @Test fun deletedAndSavedAgain() {
        open(); note("TEST neu"); val old = stored().order.copy()
        runBlocking { app.orderRepository.delete(stored().order) }
        val later = runBlocking { app.orderRepository.save(Order(customerId = old.customerId, notes = "TEST later"), emptyList()) }
        tap("Speichern"); compose.waitUntil(8_000) { done == 1 }
        println("ZZ order deleted, older form saved: there again ${runBlocking { app.orderRepository.getOrderWithLineItems(order) }?.let { "id ${it.order.id} (later one $later), note ${it.order.notes}, positions ${it.lineItems.size}, delivery note ${it.order.deliveryNoteNumber}" }}")
    }
    @Test fun projectDeletedAndSavedAgain() = runBlocking {
        seed(); val db = app.database
        val id = db.projectDao().upsert(de.chc.rechnung.zeiten.Project(name = "TEST Dach")); val p = db.projectDao().getById(id)!!
        db.timeEntryDao().upsert(de.chc.rechnung.zeiten.TimeEntry(projectId = id, date = day, minutes = 60))
        de.chc.rechnung.zeiten.Zeiten.deleteProject(app, id); de.chc.rechnung.zeiten.Zeiten.saveProject(app, p.copy(notes = "TEST neu"), opened = p)
        println("ZZ project deleted, older form saved: there again ${db.projectDao().getById(id)?.name}, hours ${db.timeEntryDao().forProject(id).size} of 1")
    }
}
