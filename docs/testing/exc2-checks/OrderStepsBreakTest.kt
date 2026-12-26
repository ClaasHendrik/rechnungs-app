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
import androidx.compose.ui.test.onNodeWithContentDescription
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
class OrderStepsBreakTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.now().minusDays(6)
    private val today = LocalDate.now()
    private val keys = de.chc.rechnung.ui.input.ShortcutRegistry()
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
    private fun open() { compose.setContent { RechnungTheme { androidx.compose.runtime.CompositionLocalProvider(de.chc.rechnung.ui.input.LocalShortcuts provides keys) { OrderEditorScreen(order, {}, onOpenProject = { println("ZZ project opened $it") }) } } }; until { count("TEST alt") > 0 } }
    private fun tap(t: String) { until { count(t) > 0 }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    /** The switch of a step: confirmed, on its way, delivered are the last three on the page. */
    private fun step(t: String) {
        val all = compose.onAllNodes(isToggleable())
        all[all.fetchSemanticsNodes().size - 3 + listOf("Bestätigt", "Unterwegs", "Geliefert").indexOf(t)].let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
    }
    private fun shown(d: LocalDate) = count(d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))

    private val gone = "Dieser Auftrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private fun delete() = runBlocking { app.orderRepository.delete(stored()) }
    private fun nothingBack(what: String) = runBlocking { assertEquals(what, null, app.database.orderDao().getById(order)); assertEquals(what, 0, app.database.orderLineItemDao().getForOrder(order).size) }

    /** Every way that saves, nothing typed: the window each time, nothing comes back, no draft invoice. */
    @Test fun deletedEveryWay() {
        open(); val drafts = invoices(); delete()
        fun refused(what: String) { until { count(gone) > 0 }; nothingBack(what); assertEquals(what, drafts, invoices()); tap("OK"); assertEquals(what, 0, count(gone)); assertTrue(what, count("TEST alt") > 0) }
        tap("Speichern"); refused("button")
        compose.runOnUiThread { assertTrue(keys.dispatch(de.chc.rechnung.ui.input.Shortcut.SAVE)) }; refused("shortcut")
        compose.onNodeWithContentDescription("Lieferschein").performClick(); refused("delivery note")
        step("Bestätigt"); tap("Festschreiben"); refused("confirmed")
        step("Unterwegs"); tap("Festschreiben und „Unterwegs“"); refused("on its way")
        step("Geliefert"); tap("Festschreiben und „Geliefert“"); refused("delivered")
        println("ZZ deleted, every way ok; toast ${org.robolectric.shadows.ShadowToast.getTextOfLatestToast()}")
    }
    /** Deleted after it was confirmed: the form is fixed, its steps still ask the store. */
    @Test fun deletedWhileFixed() {
        mark(confirmed = day); open(); val drafts = invoices(); delete(); step("Geliefert"); until { count(gone) > 0 || org.robolectric.shadows.ShadowToast.getTextOfLatestToast() != null }
        nothingBack("fixed"); println("ZZ fixed form of a deleted order: window ${count(gone)}, toast ${org.robolectric.shadows.ShadowToast.getTextOfLatestToast()}, drafts $drafts -> ${invoices()}")
    }
    /** Termine reports the delivery while „Rückgängig“ of the same step still shows. */
    @Test fun sameStepReportedWhileTheMessageShows() {
        mark(confirmed = day); open(); step("Geliefert"); until { count("Rückgängig") > 0 }; termineDelivers(); val between = dates()
        tap("Rückgängig"); until { stored().geliefertAt == null || count("Rückgängig") == 0 }
        println("ZZ same step reported in between: $between -> ${dates()}, appointments done ${runBlocking { app.database.appointmentDao().getAll().map { it.status } }}")
    }
    @Test fun deliveryNoteDate() { open(); termineDelivers(); step("Geliefert"); tap("Festschreiben und „Geliefert“"); until { shown(day) == 2 }
        assertEquals(day, runBlocking { de.chc.rechnung.print.DeliveryNotePdfRenderer.load(app, order)!!.deliveryDate }) }
    /** Finds read by slot 1: a cancelled order that only its delivery note had fixed. */
    @Test fun confirmingACancelledOrder() {
        runBlocking { app.orderRepository.deliveryNoteNumber(order, "", day); app.orderRepository.cancelAndCopy(order, day) }
        open(); val drafts = invoices(); step("Bestätigt"); val asked = count("Festschreiben"); if (asked > 0) tap("Festschreiben"); compose.waitForIdle(); runCatching { compose.waitUntil(4000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); invoices() != drafts } }
        println("ZZ cancelled, confirmed afterwards: asked $asked, drafts $drafts -> ${invoices()}, order cancelled ${stored().cancelledAt} confirmed ${stored().bestaetigtAt} invoice ${stored().invoiceId}")
    }
    @Test fun hoursForADeletedOrder() {
        de.chc.rechnung.Modules.zeiten = true
        try {
            open(); until { count("Zeiten erfassen – Projekt anlegen") > 0 }; delete()
            val seen = mutableListOf<Throwable>(); Thread.setDefaultUncaughtExceptionHandler { _, e -> seen += e }
            val r = runCatching { tap("Zeiten erfassen – Projekt anlegen"); repeat(20) { Thread.sleep(50); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.waitForIdle() } }
            println("ZZ hours for a deleted order: ${(r.exceptionOrNull() ?: seen.firstOrNull()) ?: "nothing thrown"}")
        } finally { de.chc.rechnung.Modules.zeiten = false }
    }
}
