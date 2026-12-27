package de.chc.rechnung.safety

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einkauf.Lager
import de.chc.rechnung.einkauf.StockKind
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorTermineHandlers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import de.chc.verbund.KontorTermineContract as T

/**
 * A date of an order that is stored (confirmed, on its way, delivered, cancelled) is never overwritten by a step, however old the form
 * is. Only „Rückgängig“ takes back what its own step has set. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class StoredStageDateTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.now().minusDays(6)
    private val today = LocalDate.now()
    private var order = 0L; private var product = 0L
    private fun stored() = runBlocking { app.database.orderDao().getById(order)!! }
    private fun dates() = stored().let { listOf(it.bestaetigtAt, it.unterwegsAt, it.geliefertAt) }
    private fun invoices() = runBlocking { app.database.invoiceDao().getAll().size }
    private fun mark(confirmed: LocalDate? = null, onWay: LocalDate? = null, delivered: LocalDate? = null, cancelled: LocalDate? = null) =
        runBlocking { app.orderRepository.markStages(order, confirmed, onWay, delivered, cancelled) }
    /** What the stock says after the next look. */
    private fun stock() = runBlocking {
        Lager.sync(app.database); Lager.sync(app.database)
        app.database.lagerDao().documentMovements().filter { it.documentKey == "order:$order" }.map { it.quantity to it.kind }
    }

    @Before fun seed() = runBlocking {
        Unfinished.clearAll(app); GuideSeed.base(app)
        val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde"))
        product = app.database.productDao().upsert(Product(name = "TEST Buche", unit = "RM", defaultUnitPriceNet = 80.0))
        Lager.setTracked(app.database, product, true, null, today = day.minusDays(30))
        order = app.orderRepository.save(Order(customerId = c, notes = "TEST alt"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.5, unit = "RM", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED, sourceProductId = product)))
    }
    @After fun clear() = Unfinished.clearAll(app)

    private fun termineDelivers(date: LocalDate = day) = runBlocking {
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST", date = "$date", customerId = stored().customerId, orderId = order)))), T::termin).value!!
        KontorTermineHandlers.call(app, T.DONE, T.doneJson(T.Done(t.id, true, "$date", orderDelivered = true)))
        Unit
    }
    /** A look at our own counters or the database alone doesn't let the main thread go on, and a save ends there. */
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); c() }
    private fun count(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().size
    private fun open() { compose.setContent { RechnungTheme { OrderEditorScreen(order, {}) } }; until { count("TEST alt") > 0 } }
    private fun tap(t: String) { until { count(t) > 0 }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    /** The switch of a step: confirmed, on its way, delivered are the last three on the page. */
    private fun step(t: String) {
        val all = compose.onAllNodes(isToggleable())
        all[all.fetchSemanticsNodes().size - 3 + listOf("Bestätigt", "Unterwegs", "Geliefert").indexOf(t)].let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
    }
    private fun shown(d: LocalDate) = count(d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))

    /** The case that was found: nothing typed in the older form, delivered six days ago, the step tapped today. */
    @Test fun deliveredInTheOlderForm() {
        open(); termineDelivers(); assertEquals(listOf(day, null, day), dates()); val drafts = invoices(); val booked = stock(); assertEquals(listOf(-2.5 to StockKind.LIEFERUNG), booked)
        step("Geliefert"); tap("Festschreiben und „Geliefert“"); until { shown(day) == 2 }
        assertEquals(listOf(day, null, day), dates()); assertEquals("no second draft invoice", drafts, invoices()); assertEquals("booked once", booked, stock())
    }
    @Test fun confirmedInTheOlderForm() {
        open(); termineDelivers(); val drafts = invoices()
        step("Bestätigt"); tap("Festschreiben"); until { shown(day) == 2 }
        assertEquals(listOf(day, null, day), dates()); assertEquals(drafts, invoices())
    }
    /** The form knows of the confirmation, but not of the delivery: the step has set nothing, so there is nothing to take back. */
    @Test fun confirmedFormDeliveredElsewhere() {
        mark(confirmed = day.minusDays(1)); open(); termineDelivers()
        step("Geliefert"); until { shown(day) == 1 }
        assertEquals(listOf(day.minusDays(1), null, day), dates()); assertEquals(0, count("Rückgängig"))
    }
    /** „Rückgängig“ of one step leaves what another app has reported. */
    @Test fun undoTakesBackOnlyItsOwnStep() {
        mark(confirmed = day.minusDays(1)); open(); termineDelivers()
        step("Unterwegs"); until { count("Rückgängig") > 0 }; assertEquals(listOf(day.minusDays(1), today, day), dates())
        tap("Rückgängig"); until { stored().unterwegsAt == null }
        assertEquals(listOf(day.minusDays(1), null, day), dates()); compose.waitForIdle(); assertEquals("the form shows it, too", 1, shown(day))
    }
    @Test fun reportedWhileTheMessageShows() {
        mark(confirmed = day.minusDays(1)); open(); step("Unterwegs"); until { count("Rückgängig") > 0 }; termineDelivers()
        tap("Rückgängig"); until { stored().unterwegsAt == null }; assertEquals(listOf(day.minusDays(1), null, day), dates())
    }
    /** After „Rückgängig“ the date is free again. Stock: out, back, out, so once in the end. */
    @Test fun undoThenDeliveredAgain() {
        mark(confirmed = day); open(); val drafts = invoices()
        step("Geliefert"); until { count("Rückgängig") > 0 }; assertEquals(today, stored().geliefertAt); assertEquals(1, stock().size)
        tap("Rückgängig"); until { stored().geliefertAt == null }; assertEquals("given back", 0.0, stock().sumOf { it.first }, 0.0)
        until { count("Rückgängig") == 0 }; step("Geliefert"); until { stored().geliefertAt == today }
        assertEquals(listOf(day, null, today), dates()); assertEquals("booked once in the end", -2.5, stock().sumOf { it.first }, 0.0); assertEquals(drafts, invoices())
    }
    /** An older form must not bring back a date that was taken back elsewhere. */
    @Test fun aDateTakenBackStaysAway() {
        val first = runBlocking { app.orderRepository.step(order, bestaetigtAt = day, geliefertAt = day) }
        open(); until { shown(day) == 2 }
        runBlocking { app.orderRepository.undo(first) }; assertEquals("a confirmation stays", listOf(day, null, null), dates())
        step("Unterwegs"); until { stored().unterwegsAt == today }; assertEquals(null, stored().geliefertAt)
    }

    /** The place that stores, for every caller. */
    @Test fun storedDatesWin() {
        mark(day, day, day); val drafts = invoices()
        mark(today, today, today); assertEquals(listOf(day, day, day), dates()); assertEquals(drafts, invoices())
        termineDelivers(today); assertEquals(listOf(day, day, day), dates())
        mark(cancelled = day); mark(cancelled = today); assertEquals(day, stored().cancelledAt)
        assertTrue("one copy only", runCatching { runBlocking { app.orderRepository.cancelAndCopy(order, today) } }.isFailure); assertEquals(day, stored().cancelledAt)
    }
    /** An order that is still open: a save doesn't write dates, that is up to the steps. */
    @Test fun saveKeepsTheDates() = runBlocking {
        app.database.orderDao().upsert(stored().copy(unterwegsAt = day)); val o = app.orderRepository.getOrderWithLineItems(order)!!
        app.orderRepository.save(o.order.copy(notes = "TEST neu", unterwegsAt = today, geliefertAt = today), o.lineItems, editing = true)
        assertEquals(listOf(null, day, null), dates()); assertEquals("TEST neu", stored().notes)
    }
}
