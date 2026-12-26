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
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.flow.first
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

/** Second check of 58fb4ef6 and b81d90b3: the order is cancelled or deleted while its page is open. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
open class CancelledOrderBreakTest {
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

    /** A look at our own counters or the database alone doesn't let the main thread go on, and a save ends there. */
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); c() }
    private fun count(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().size
    private fun tap(t: String) { until { count(t) > 0 }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    /** The switch of a step: confirmed, on its way, delivered are the last three on the page. */
    private fun step(t: String) {
        val all = compose.onAllNodes(isToggleable())
        all[all.fetchSemanticsNodes().size - 3 + listOf("Bestätigt", "Unterwegs", "Geliefert").indexOf(t)].let { it.performScrollTo(); it.performClick() }; compose.waitForIdle()
    }

    private val gone = "Dieser Auftrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val off = "Der Auftrag wurde inzwischen storniert und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val turn = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
    private fun openTurnable() { turn.setContent { RechnungTheme { OrderEditorScreen(order, {}, onOpenProject = { opened += it }) } }; until { count("TEST alt") > 0 } }
    private val opened = mutableListOf<Long>()
    private fun cancel() = runBlocking { app.orderRepository.cancelAndCopy(order, day).newOrderId }
    private fun everything() = runBlocking { val d = app.database; listOf(d.orderDao().getById(order), d.orderDao().observeAll().first().map { it.id }, d.invoiceDao().getAll().map { it.id }, d.projectDao().getAll().map { it.id to it.orderId }, d.orderLineItemDao().getForOrder(order)) }
    private fun refused(what: String, sentence: String, before: List<Any?>) { until { count(sentence) > 0 }; assertEquals(what, before, everything()) }
    /** Two taps before the page is drawn again. */
    private fun twice(m: androidx.compose.ui.test.SemanticsMatcher) { until { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
        val a = compose.onAllNodes(m)[0].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!; compose.runOnUiThread { a(); a() }; compose.waitForIdle() }
    private fun pause(ms: Long = 1500) { val end = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < end) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.waitForIdle(); Thread.sleep(20) } }
    private inline fun hours(block: () -> Unit) { val b = de.chc.rechnung.Modules.zeiten; de.chc.rechnung.Modules.zeiten = true; try { block() } finally { de.chc.rechnung.Modules.zeiten = b } }
    private val hoursButton = "Zeiten erfassen – Projekt anlegen"
    private val button = hasText(hoursButton) and androidx.compose.ui.test.hasClickAction()
    private fun toStep(i: Int) = compose.onAllNodes(isToggleable()).let { it[it.fetchSemanticsNodes().size - 3 + i] }.performScrollTo()

    @Test fun refusedThenTurned() {
        mark(confirmed = day); openTurnable(); cancel(); val before = everything()
        step("Geliefert"); refused("delivered", off, before)
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle(); pause(300)
        println("ZZ after a turn: window ${count(off)}, page ${count("TEST alt")}, switch on ${runCatching { toStep(2).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState] }}")
        if (count(off) > 0) tap("OK"); step("Unterwegs"); pause(); assertEquals("after a turn", before, everything())
    }
    @Test fun undoTwiceAndAfterADeletion() {
        mark(confirmed = day); openTurnable(); step("Geliefert"); val m = hasText("Rückgängig") and androidx.compose.ui.test.hasClickAction(); until { count("Rückgängig") > 0 }
        cancel(); val before = everything(); twice(m); refused("undo", off, before); assertEquals("one window", 1, count(off)); tap("OK"); pause(300); assertEquals("no second one", 0, count(off)); assertEquals(before, everything())
    }
    @Test fun undoOfADeletedOrder() {
        mark(confirmed = day); openTurnable(); step("Geliefert"); until { count("Rückgängig") > 0 }; runBlocking { app.orderRepository.delete(stored()) }; val before = everything()
        tap("Rückgängig"); pause(); assertEquals(before, everything()); println("ZZ undo of a deleted order: window ${count(gone)}, toast ${org.robolectric.shadows.ShadowToast.getTextOfLatestToast()}")
    }
    /** Nothing in between: undo takes the step back, twice does no harm, the stock follows. */
    @Test fun undoAsBefore() {
        mark(confirmed = day); openTurnable(); step("Geliefert"); until { count("Rückgängig") > 0 }; assertEquals(1, stock().size); twice(hasText("Rückgängig") and androidx.compose.ui.test.hasClickAction()); until { stored().geliefertAt == null }; pause(300)
        assertEquals(listOf(day, null, null), dates()); assertEquals(0.0, stock().sumOf { it.first }, 0.0); step("Geliefert"); until { stored().geliefertAt == today }
    }
    @Test fun hoursDeleted() = hours {
        openTurnable(); runBlocking { app.orderRepository.delete(stored()) }; val before = everything(); twice(button); refused("hours", gone, before); assertEquals(0, opened.size)
        tap("OK"); turn.emulateSavedInstanceStateRestore(); pause(300); println("ZZ hours, deleted, turned: page ${count("TEST alt")}, button ${count(hoursButton)}"); assertEquals(before, everything())
    }
    @Test fun hoursTwiceOneProject() = hours {
        openTurnable(); twice(button); until { opened.isNotEmpty() }; pause(); assertEquals(1, mine().size); println("ZZ hours twice: opened $opened")
    }
    /** The project was made elsewhere while the page was open. */
    @Test fun hoursProjectThere() = hours {
        openTurnable(); pause(300); val id = runBlocking { de.chc.rechnung.zeiten.Zeiten.projectFromOrder(app, order) }; tap(hoursButton); until { opened.isNotEmpty() }
        assertEquals(listOf(id), opened); assertEquals(listOf(id), mine())
    }
    /** Cancelled and copied while the page was open: whose project do the hours get? */
    @Test fun hoursCancelled() = hours {
        mark(confirmed = day); openTurnable(); pause(300); val copy = cancel(); val before = everything(); tap(hoursButton); pause()
        println("ZZ HOURS FOR A CANCELLED ORDER: window ${count(off)}, opened $opened, projects ${runBlocking { app.database.projectDao().getAll().map { it.orderId } }} (order $order cancelled, copy $copy), changed ${before != everything()}")
    }
    @Test fun hoursCancelledProjectMoved() = hours {
        mark(confirmed = day); val id = runBlocking { de.chc.rechnung.zeiten.Zeiten.projectFromOrder(app, order) }; openTurnable(); pause(300); val copy = cancel()
        println("ZZ button with a project: ${count("Projekt öffnen (Zeiten)")}"); tap("Projekt öffnen (Zeiten)"); pause(); assertEquals(listOf(id), opened); assertEquals(copy, runBlocking { app.database.projectDao().getById(id) }!!.orderId)
    }
    private fun mine() = runBlocking { app.database.projectDao().getAll().filter { it.orderId == order }.map { it.id } }
    @Test fun cancelTappedTwice() {
        mark(confirmed = day); openTurnable(); val before = runBlocking { app.database.orderDao().observeAll().first().size }; tap("Stornieren und als neuen Auftrag kopieren"); twice(hasText("Stornieren und kopieren") and androidx.compose.ui.test.hasClickAction()); pause()
        println("ZZ CANCEL TAPPED TWICE AT ONCE: new orders ${runBlocking { app.database.orderDao().observeAll().first().size } - before}")
    }
    @Test fun cancelledAgainInAnOlderForm() {
        mark(confirmed = day); openTurnable(); cancel(); val before = everything(); val label = compose.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString { t -> t.text } }.filter { "tornier" in it }
        println("ZZ cancel buttons $label"); tap(label.first()); tap("Stornieren und kopieren"); pause()
        println("ZZ CANCELLED A SECOND TIME: orders ${before[1]} -> ${everything()[1]}, window ${count(off)}")
    }
    @Test fun cancelledAfterDeletion() {
        mark(confirmed = day); openTurnable(); runBlocking { app.orderRepository.delete(stored()) }; val before = everything(); val seen = mutableListOf<Throwable>(); Thread.setDefaultUncaughtExceptionHandler { _, e -> seen += e }
        val label = compose.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString { t -> t.text } }.first { "tornier" in it }
        val r = runCatching { tap(label); tap("Stornieren und kopieren"); pause() }
        println("ZZ CANCEL A DELETED ORDER: ${(r.exceptionOrNull() ?: seen.firstOrNull()) ?: "nothing thrown"}, same ${runCatching { before == everything() }.getOrNull()}")
    }
    /** Termine, on an order cancelled since: done with delivery, done alone, done again, and the date for the invoice. */
    @Test fun termineOnACancelledOrder() {
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST", date = "$day", customerId = stored().customerId, orderId = order)))), T::termin).value!!
        mark(confirmed = day); cancel(); val before = everything()
        fun done(d: T.Done) = T.json(KontorTermineHandlers.call(app, T.DONE, T.doneJson(d)))
        repeat(2) { assertTrue(done(T.Done(t.id, true, "$day", orderDelivered = true))!!.contains("Der Auftrag ist storniert.")) }
        assertTrue(done(T.Done(t.id, true, "$day", orderDelivered = false, takeDateForInvoice = true))!!.contains("Der Auftrag ist storniert.")); assertEquals("GEPLANT", runBlocking { app.database.appointmentDao().getById(t.id) }!!.status); assertEquals(before, everything())
        done(T.Done(t.id, true, "$day", orderDelivered = false)); assertEquals("ERLEDIGT", runBlocking { app.database.appointmentDao().getById(t.id) }!!.status); assertEquals(before, everything()); assertEquals(0.0, stock().sumOf { it.first }, 0.0)
    }
    @Test fun aLivingOrderAsBefore() {
        val drafts = invoices(); openTurnable(); step("Geliefert"); tap("Festschreiben und „Geliefert“"); until { stored().geliefertAt != null }; assertEquals(listOf(today, null, today), dates()); assertEquals(drafts + 1, invoices()); assertEquals(listOf(-2.5), stock().map { it.first })
    }
}

@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class CancelledOrderBreakTabletTest : CancelledOrderBreakTest()
