package de.chc.rechnung.safety

import androidx.compose.ui.test.assertIsNotEnabled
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
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.OrderRepository
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorTermineHandlers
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
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as T

/** A cancelled order takes no further step, from its own page, from a form that is older, or from Termine, and gets no draft invoice. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class CancelledOrderTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 20)
    private val cancelled = "Der Auftrag wurde inzwischen storniert und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val deleted = "Dieser Auftrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private var order = 0L
    private val opened = mutableListOf<Long>()
    private fun stored() = runBlocking { app.database.orderDao().getById(order)!! }
    private fun invoices() = runBlocking { app.database.invoiceDao().getAll().size }
    private fun cancel() { runBlocking { app.orderRepository.cancelAndCopy(order, day) } }
    private fun confirm() { runBlocking { app.orderRepository.markStages(order, bestaetigtAt = day) } }
    /** Fixed by its delivery note only: the one that got a draft invoice after it was cancelled. */
    private fun deliveryNote() { runBlocking { app.orderRepository.deliveryNoteNumber(order, "", day) } }

    @Before fun seed() = runBlocking {
        Unfinished.clearAll(app); GuideSeed.base(app)
        val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde"))
        order = app.orderRepository.save(Order(customerId = c, notes = "TEST alt"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.5, unit = "RM", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED)))
    }
    @After fun clear() = Unfinished.clearAll(app)

    private fun count(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().size
    /** A look at the database alone doesn't let the main thread go on, and a save ends there. */
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); c() }
    private fun open() { compose.setContent { RechnungTheme { OrderEditorScreen(order, {}, onOpenOrder = { opened += it }) } }; until { count("TEST alt") > 0 } }
    private fun tap(t: String) { until { count(t) > 0 }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    /** Confirmed, on its way, delivered are the last three switches of the page. */
    private fun step(i: Int) = compose.onAllNodes(isToggleable()).let { all -> all[all.fetchSemanticsNodes().size - 3 + i] }.performScrollTo()
    /** The window, the page stays, and nothing was stored. */
    private fun refused(before: Order, drafts: Int) {
        until { count(cancelled) > 0 }; tap("OK"); assertEquals(0, count(cancelled)); assertTrue("the page stays", count("TEST alt") > 0)
        assertEquals("nothing stored", before, stored()); assertEquals("no draft invoice", drafts, invoices())
    }

    @Test fun itsPageOffersNoStep() {
        deliveryNote(); cancel(); open(); val before = stored(); val drafts = invoices()
        for (i in 0..2) { step(i).assertIsNotEnabled(); step(i).performClick(); compose.waitForIdle(); assertEquals("nothing is asked", 0, count("Auftrag bestätigen und festschreiben?")) }
        assertEquals(before, stored()); assertEquals(drafts, invoices()); assertEquals("nothing here can be taken back any more", 0, said())
    }
    private fun said() = compose.onAllNodes(hasText("können Sie direkt nach dem Setzen rückgängig machen", substring = true)).fetchSemanticsNodes().size
    @Test fun otherOrdersSayWhatCanBeTakenBack() { confirm(); open(); assertEquals(1, said()) }
    @Test fun confirmedInAnOlderForm() {
        deliveryNote(); open(); cancel(); val before = stored(); val drafts = invoices()
        step(0).performClick(); tap("Festschreiben"); refused(before, drafts)
        step(2).performClick(); tap("Festschreiben und „Geliefert“"); refused(before, drafts)
    }
    @Test fun deliveredInAnOlderForm() {
        confirm(); open(); cancel(); val before = stored(); val drafts = invoices()
        step(1).performClick(); refused(before, drafts); step(2).performClick(); refused(before, drafts)
    }
    /** The step was taken before the cancellation. The cancelled order stays as it was, and the page says why. */
    @Test fun undoAfterTheCancellation() {
        confirm(); open(); step(2).performClick(); until { count("Rückgängig") > 0 }; cancel(); val before = stored(); assertTrue(before.geliefertAt != null)
        tap("Rückgängig"); refused(before, invoices())
    }
    private fun orders() = runBlocking { app.database.orderDao().observeAll().first().size }
    private fun projects() = runBlocking { app.database.projectDao().getAll() }
    private fun withHours(test: () -> Unit) { val b = de.chc.rechnung.Modules.zeiten; de.chc.rechnung.Modules.zeiten = true; try { test() } finally { de.chc.rechnung.Modules.zeiten = b } }
    /** The hours belong to the copy. From the older form they would hang on the cancelled order. */
    @Test fun hoursInAnOlderForm() = withHours {
        confirm(); open(); cancel(); val before = stored(); val n = projects()
        tap("Zeiten erfassen – Projekt anlegen"); refused(before, invoices()); assertEquals("no project", n, projects())
    }
    private fun cancelInThePage() { tap("Stornieren und als neuen Auftrag kopieren"); tap("Stornieren und kopieren") }
    @Test fun cancelledAgainInAnOlderForm() {
        confirm(); open(); cancel(); val before = stored(); val n = orders()
        cancelInThePage(); refused(before, invoices()); assertEquals("no second copy", n, orders()); assertEquals("not opened", emptyList<Long>(), opened)
    }
    @Test fun cancelledTwiceAtOnce() {
        confirm(); open(); val n = orders(); tap("Stornieren und als neuen Auftrag kopieren")
        val button = compose.onNodeWithText("Stornieren und kopieren").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        compose.runOnUiThread { button(); button() }; until { opened.isNotEmpty() }; compose.waitForIdle()
        assertEquals("one copy", n + 1, orders()); assertEquals("opened once", 1, opened.size); assertEquals("nothing to complain about", 0, count(cancelled))
    }
    @Test fun cancelledAfterItWasDeleted() {
        confirm(); open(); val n = orders(); val drafts = invoices(); runBlocking { app.orderRepository.delete(stored()) }
        cancelInThePage(); until { count(deleted) > 0 }; tap("OK"); assertTrue("the page stays", count("TEST alt") > 0)
        assertEquals("nothing stored", n - 1, orders()); assertEquals(drafts, invoices()); assertEquals(emptyList<Long>(), opened)
    }
    @Test fun copiedOnceInTheStore() = runBlocking {
        confirm(); cancel(); val n = orders(); val before = stored()
        assertTrue(runCatching { app.orderRepository.cancelAndCopy(order, day) }.exceptionOrNull() is OrderRepository.FixedMeanwhile)
        assertTrue(runCatching { app.orderRepository.cancelAndCopy(999_999) }.exceptionOrNull() is OrderRepository.DeletedMeanwhile)
        assertEquals(n, orders()); assertEquals(before, stored())
    }
    @Test fun inTheStore() = runBlocking {
        deliveryNote(); cancel(); val before = stored(); val drafts = invoices(); val r = app.orderRepository
        for (way in listOf<suspend () -> Any>({ r.step(order, bestaetigtAt = day) }, { r.step(order, unterwegsAt = day) }, { r.markStages(order, geliefertAt = day) }))
            assertTrue("refused", runCatching { way() }.exceptionOrNull() is OrderRepository.FixedMeanwhile)
        r.markStages(order, cancelledAt = day.plusDays(1)); assertEquals("the day it was cancelled stays", day, stored().cancelledAt)
        assertEquals(before, stored()); assertEquals(drafts, invoices())
    }
    /** Termine has refused it before: its own sentence, and neither the order nor the appointment changes. */
    @Test fun reportedByTermine() {
        deliveryNote()
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST", date = "$day", customerId = stored().customerId, orderId = order)))), T::termin).value!!
        cancel(); val before = stored(); val drafts = invoices()
        val answer = T.json(KontorTermineHandlers.call(app, T.DONE, T.doneJson(T.Done(t.id, true, "$day", orderDelivered = true))))
        assertTrue("$answer", answer!!.contains("Der Auftrag ist storniert."))
        assertEquals(before, stored()); assertEquals(drafts, invoices()); assertEquals("GEPLANT", runBlocking { app.database.appointmentDao().getById(t.id) }!!.status)
    }
}
