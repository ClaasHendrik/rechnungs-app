package de.chc.rechnung.safety

import androidx.compose.runtime.getValue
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
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.*
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 773: the order form saves only what the user has changed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OrderSavesOnlyChangesTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val line = OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "RM", unitPriceNet = 90.0, taxRateType = TaxRateType.REDUCED)
    private fun new() = runBlocking {
        GuideSeed.base(app)
        app.orderRepository.save(Order(customerId = app.database.customerDao().upsert(Customer(name = "TEST Kunde")), notes = "TEST alt"), listOf(line))
    }
    private fun now(id: Long) = runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.let { OrderRecord(it.order, it.lineItems) } }
    private fun save(from: OrderRecord, o: Order, l: List<OrderLineItem>, a: Map<String, ClashAnswer> = emptyMap()) = runBlocking {
        val v = OrderParts.all(true).valuesOf(from)
        try { app.orderRepository.save(o, l, editing = true, edit = FormEdit(FormStart(v, v), a, true)); emptyList() } catch (e: NeedsAnswer) { e.clashes }
    }
    private fun elsewhere(id: Long, change: (OrderRecord) -> OrderRecord) = runBlocking { change(now(id)).let { app.orderRepository.save(it.order, it.lines) } }

    @Test fun positionsChangedElsewhereStay() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 5.0), line.copy(description = "TEST Eiche"))) }
        assertTrue(save(opened, opened.order.copy(notes = "TEST neu"), opened.lines).isEmpty())
        assertEquals("TEST neu", now(id).order.notes); assertEquals(listOf(5.0, 2.0), now(id).lines.map { it.quantity })
    }
    @Test fun bothChangedPositionsShowsLinesAndTotal() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(unitPriceNet = 95.0))) }
        val mine = listOf(line.copy(quantity = 3.0))
        val c = save(opened, opened.order, mine).single()
        fun String.plain() = replace('\u00a0', ' ')
        assertEquals("2 RM TEST Buche zu 95,00 €\nGesamt: 190,00 €", c.stored.plain()); assertEquals("3 RM TEST Buche zu 90,00 €\nGesamt: 270,00 €", c.entered.plain())
        assertEquals("nothing written", 95.0, now(id).lines.single().unitPriceNet, 0.0)
        assertTrue(save(opened, opened.order, mine, mapOf(c.key to ClashAnswer(c.storedValue, false))).isEmpty()); assertEquals(95.0, now(id).lines.single().unitPriceNet, 0.0)
        assertTrue(save(opened, opened.order, mine, mapOf(c.key to ClashAnswer(c.storedValue, true))).isEmpty()); assertEquals(3.0, now(id).lines.single().quantity, 0.0)
    }
    /** Columns no form writes have their own ways; every other one is in a part. */
    @Test fun everyColumnIsInAPart() {
        val d = LocalDate.of(2026, 1, 1)
        val a = Order(customerId = 1, orderDate = d); val b = Order(0, 2, d.plusDays(1), "b", true, "b", "b", "b", "b", "b", "b", d, d, d, d, 2, "b", 2, 2, "b", "b", 2, 2, "b")
        val fields = Order::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals("the two differ everywhere", listOf("id"), fields.filter { it.get(a) == it.get(b) }.map { it.name })
        var r = OrderRecord(a, emptyList()); OrderParts.all(true).forEach { r = it.take(r, OrderRecord(b, listOf(line))) }
        assertEquals(setOf("bestaetigtAt", "unterwegsAt", "geliefertAt", "cancelledAt", "invoiceId", "deliveryNoteNumber", "deliveryNoteYear", "deliveryNoteSeq", "deliveryNoteSeries",
            "internalNote", "internalNoteRev", "internalNoteChangedAt", "internalNoteChangedBy"), fields.filter { it.get(r.order) != it.get(b) }.map { it.name }.toSet())
        assertEquals(listOf(line), r.lines)
    }

    private var open by mutableStateOf(true)
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().isNotEmpty()
    private fun wait(t: String, part: Boolean = false) = compose.waitUntil(30_000) { there(t, part) }
    private fun note(t: String) { compose.onNode(hasSetTextAction() and hasText("Notizen")).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun show(id: Long) { compose.setContent { RechnungTheme { if (open) OrderEditorScreen(id, onDone = { open = false }) } }; wait("TEST alt") }

    @Test fun formAsksAndStoresTheAnswer() {
        val id = new(); show(id); note("TEST von hier")
        elsewhere(id) { it.copy(order = it.order.copy(notes = "TEST von dort"), lines = listOf(line.copy(quantity = 7.0))) }
        compose.onNode(hasText("Auftrag speichern") or hasText("Speichern")).performScrollTo().performClick(); wait("Inzwischen geändert")
        assertEquals("TEST von dort", now(id).order.notes)
        compose.onNode(hasText("Ihre Eingabe: TEST von hier", true)).performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        compose.waitUntil(30_000) { !there("Notizen") }
        assertEquals("TEST von hier" to 7.0, now(id).let { it.order.notes to it.lines.single().quantity })
    }

    /** Positions changed elsewhere, then „bestätigen“: not before the user has seen them. */
    @Test fun nothingFinalWithUnseenContent() {
        val id = new(); show(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 7.0))) }
        confirm(); compose.waitUntil(30_000) { there("7", true) && compose.onAllNodes(hasSetTextAction() and hasText("7", true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("not confirmed yet", null, now(id).order.bestaetigtAt)
        confirm(); compose.waitUntil(30_000) { there("Notizen", true); now(id).order.bestaetigtAt != null }
        assertEquals(7.0, now(id).lines.single().quantity, 0.0)
    }
    private fun confirm() {
        val label = compose.onNode(hasText("Bestätigt (festschreiben)")).performScrollTo().fetchSemanticsNode().boundsInRoot.center.y
        val switches = compose.onAllNodes(androidx.compose.ui.test.isToggleable())
        switches[switches.fetchSemanticsNodes().withIndex().minBy { kotlin.math.abs(it.value.boundsInRoot.center.y - label) }.index].performClick()
        wait("Festschreiben"); compose.onNode(hasText("Festschreiben")).performClick(); compose.waitForIdle()
    }
}
