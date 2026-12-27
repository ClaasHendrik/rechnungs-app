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
class OrderFixedMeanwhileTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val rest = " und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val delivered = "Der Auftrag wurde inzwischen als geliefert gemeldet$rest"
    @Before @After fun clear() = Unfinished.clearAll(app)

    private var order = 0L; private var done = 0; private var visit by mutableStateOf(1)
    private val day = LocalDate.of(2026, 12, 20)
    private fun stored() = runBlocking { app.orderRepository.getOrderWithLineItems(order)!! }
    private fun seed() = runBlocking {
        GuideSeed.base(app)
        val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde"))
        order = app.orderRepository.save(Order(customerId = c, notes = "TEST alt"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.5, unit = "RM", unitPriceNet = 80.1234, taxRateType = TaxRateType.REDUCED)))
    }
    private fun open() {
        seed()
        compose.setContent { RechnungTheme { key(visit) { if (visit > 0) DraftScope(persistAs = "order", recordId = order, storeKey = "v$visit",
            stillEditable = { app.database.orderDao().getById(it)?.isFixed == false }) { OrderEditorScreen(order, { done++ }) } } } }
        until { there("Notizen") && there("TEST alt") } // loaded: before that nothing can be saved
    }
    /** What the Termine app does. */
    private fun termineDelivers() = runBlocking {
        val o = stored().order
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST", date = "$day", customerId = o.customerId, orderId = order)))), T::termin).value!!
        KontorTermineHandlers.call(app, T.DONE, T.doneJson(T.Done(t.id, true, "$day", orderDelivered = true)))
        assertEquals(day, stored().order.geliefertAt)
    }
    /** A look at our own counters or the database alone doesn't let the main thread go on, and a save ends there. */
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); c() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun note(t: String) { compose.onNode(hasSetTextAction() and hasText("Notizen")).let { it.performScrollTo(); it.performTextReplacement(t) }; compose.waitForIdle() }
    private fun tap(t: String) { compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun refused() {
        until { there(delivered) }
        assertEquals("the page stays", 0, done)
        tap("OK"); assertFalse(there(delivered)); assertTrue("the input stays", there("TEST neu"))
        stored().let { assertEquals("TEST alt", it.order.notes); assertEquals(2.5, it.lineItems.single().quantity, 0.0); assertEquals(day, it.order.geliefertAt); assertEquals(day, it.order.bestaetigtAt) }
    }

    @Test fun saving() {
        open(); note("TEST neu"); termineDelivers()
        tap("Speichern"); refused()
        tap("Speichern"); refused() // the second tap says the same
        // Left and opened again: the order as it is, nothing is offered that can't be saved.
        visit = 0; compose.waitForIdle(); visit = 2; until { there("Notizen") }
        assertFalse(there("Weiter bearbeiten")); assertFalse(there("TEST neu"))
    }
    @Test fun deliveryNote() { open(); note("TEST neu"); termineDelivers(); compose.onNodeWithContentDescription("Lieferschein").performClick(); refused(); assertEquals(null, stored().order.deliveryNoteNumber) }
    @Test fun stage() {
        open(); note("TEST neu"); termineDelivers()
        compose.onAllNodes(isToggleable()).let { all -> all[all.fetchSemanticsNodes().size - 1] }.let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
        tap("Festschreiben und „Geliefert“"); refused(); assertFalse("no step is shown as set", there("Festgeschrieben"))
    }
    /** Nothing was changed, so nothing is lost and nothing needs to be said. */
    @Test fun withoutAChange() { open(); termineDelivers(); tap("Speichern"); until { done == 1 }; assertFalse(there(delivered)) }

    private fun reason(change: suspend () -> Unit): String? = runBlocking {
        seed(); val o = stored(); change()
        val r = runCatching { app.orderRepository.save(o.order.copy(notes = "TEST neu"), o.lineItems, editing = true) }
        assertEquals("TEST alt", stored().order.notes); r.exceptionOrNull()?.message
    }
    @Test fun whatElseFixesAnOrder() {
        assertEquals("Der Auftrag wurde inzwischen festgeschrieben$rest", reason { app.orderRepository.markStages(order, bestaetigtAt = day) })
        assertEquals("Der Auftrag wurde inzwischen festgeschrieben$rest", reason { app.orderRepository.deliveryNoteNumber(order, "", day) })
        assertEquals("Der Auftrag wurde inzwischen storniert$rest", reason { app.orderRepository.markStages(order, bestaetigtAt = day, geliefertAt = day); app.orderRepository.cancelAndCopy(order, day) })
        assertEquals(delivered, reason { app.orderRepository.markStages(order, bestaetigtAt = day, geliefertAt = day) })
    }
    /** A changed position counts as a change, too, and who only passes a fixed order on is not refused. */
    @Test fun positions() = runBlocking {
        seed(); val o = stored(); app.orderRepository.markStages(order, bestaetigtAt = day, geliefertAt = day)
        for (l in listOf(o.lineItems.map { it.copy(quantity = 5.0) }, emptyList(), o.lineItems + o.lineItems))
            assertEquals(delivered, runCatching { app.orderRepository.save(o.order, l, editing = true) }.exceptionOrNull()?.message)
        assertEquals(order, app.orderRepository.save(o.order, o.lineItems, editing = true))
        assertEquals(order, app.orderRepository.save(o.order.copy(notes = "TEST neu"), o.lineItems))
        assertEquals("TEST alt", stored().order.notes)
    }
}
