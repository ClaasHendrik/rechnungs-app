package de.chc.rechnung.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A position comes in or goes: the cursor never ends up in the amount of another one, where typing on would change it unseen.
 * On a document of nine positions, longer than the screen. Offer, invoice and order. Pictures with SHOTS=<folder>.
 */
abstract class PositionCursor(private val name: String, override val systemFontScale: Float) : ScreenWalk() {
    private val amounts = hasText("Menge") and hasSetTextAction()
    private val descriptions = hasText("Beschreibung") and hasSetTextAction()
    private val remove = hasContentDescription("Position entfernen") and hasClickAction()
    private fun texts() = compose.onAllNodes(amounts).fetchSemanticsNodes().map { it.config[SemanticsProperties.EditableText].text }
    /** The position whose amount has the cursor, counted from 0; -1: none. */
    private fun cursor() = compose.onAllNodes(amounts).fetchSemanticsNodes().indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true }
    private fun focused() = compose.onAllNodes(isFocused()).fetchSemanticsNodes().map { it.id }
    private fun rest() = repeat(20) { compose.mainClock.advanceTimeBy(50); compose.waitForIdle() }
    private fun enter(i: Int) { val f = compose.onAllNodes(amounts)[i]; scrollTo(f); tap(f); rest(); assertEquals("the test has the cursor in $i", i, cursor()) }
    private fun picture(what: String) { System.getenv("SHOTS")?.let { captureScreenRoboImage("$it/" + name + "_" + what + ".png") } }

    private fun open(page: String, prepare: suspend (customerId: Long) -> Unit = {}): Long {
        seedCustomer()
        val n = 1..9
        fun q(i: Int) = i + 1.5
        fun p(i: Int) = 9.99 * i
        val id = runBlocking {
            val c = app.database.customerDao().observeAll().first().first { it.name == GuideSeed.TEST_MARIA.name }.id
            prepare(c)
            when (page) {
                "offer" -> app.offerRepository.saveDraft(app.offerRepository.newDraft(c), n.map { OfferLineItem(offerId = 0, position = it, description = "TEST Pos $it", quantity = q(it), unit = "Ster", unitPriceNet = p(it), taxRateType = TaxRateType.STANDARD) })
                "order" -> app.orderRepository.save(Order(customerId = c), n.map { OrderLineItem(orderId = 0, position = it, description = "TEST Pos $it", quantity = q(it), unit = "Ster", unitPriceNet = p(it), taxRateType = TaxRateType.STANDARD) })
                else -> GuideSeed.draft(app, c).also { id ->
                    val d = app.invoiceRepository.getInvoiceWithLineItems(id)!!
                    app.invoiceRepository.saveDraft(d.invoice, n.map { d.lineItems.first().copy(id = 0, position = it, description = "TEST Pos $it", quantity = q(it), unitPriceNet = p(it)) })
                }
            }
        }
        compose.setContent {
            RechnungTheme {
                when (page) {
                    "offer" -> OfferEditorScreen(id, onDone = {}, onOpenInvoice = {}, onOpenOffer = {})
                    "order" -> OrderEditorScreen(id, onDone = {})
                    else -> InvoiceEditorScreen(id, onDone = {}, onPreview = {})
                }
            }
        }
        compose.waitUntil(30_000) { texts().size == 9 }
        rest()
        return id
    }

    private fun stored(page: String, id: Long): List<String> = runBlocking {
        when (page) {
            "offer" -> app.database.offerDao().getWithLineItems(id)!!.lineItems.map { "${it.description}|${it.quantity}|${it.unitPriceNet}" }
            "order" -> app.orderRepository.getOrderWithLineItems(id)!!.lineItems.map { "${it.description}|${it.quantity}|${it.unitPriceNet}" }
            else -> app.invoiceRepository.getInvoiceWithLineItems(id)!!.lineItems.map { "${it.description}|${it.quantity}|${it.unitPriceNet}" }
        }
    }

    private fun free(page: String) {
        val id = open(page); val before = stored(page, id); val old = texts()
        enter(2)
        press(button("Frei")); compose.waitUntil(20_000) { texts().size == 10 }; rest()
        picture("frei_$page")
        assertEquals("amounts", old + "1", texts())
        val new = compose.onAllNodes(descriptions)[9]; val n = new.fetchSemanticsNode()
        assertTrue("the new description is on the screen: ${n.boundsInRoot} of ${n.size}", n.boundsInRoot.height >= n.size.height - 1)
        assertEquals("the new description has the cursor", listOf(n.id), focused())
        assertEquals("nothing is selected", TextRange(0), n.config.getOrNull(SemanticsProperties.TextSelectionRange))
        compose.onNode(isFocused()).performTextInput("TEST Anfahrt"); rest()
        assertEquals("the others keep their amounts", old + "1", texts())
        // Only once: going back to another one stays there.
        enter(2); rest(); assertEquals(2, cursor())
        press(button(if (page == "order") "Speichern" else "Änderungen speichern (noch keine Nummer)"))
        waitDb { stored(page, id).size == 10 }
        assertEquals("stored", before + "TEST Anfahrt|1.0|0.0", stored(page, id))
    }

    private fun removed(page: String) {
        open(page); val old = texts()
        // The one with the cursor goes: the cursor must not slip into the next one.
        enter(3); press(compose.onAllNodes(remove)[3]); compose.waitUntil(20_000) { texts().size == 8 }; rest()
        assertEquals(old.filterIndexed { i, _ -> i != 3 }, texts())
        assertEquals("the cursor is in no amount", -1, cursor())
    }

    private fun backAgain(page: String) {
        open(page); val old = texts()
        // Another one before it goes and comes back: the cursor stays in its own position both times.
        enter(4); press(compose.onAllNodes(remove)[1]); compose.waitUntil(20_000) { texts().size == 8 }; rest()
        assertEquals("the cursor after removing", old[4], texts().getOrNull(cursor()))
        val undo = hasText("Rückgängig") and hasClickAction()
        waitFor(undo); tap(compose.onAllNodes(undo)[0]); compose.waitUntil(20_000) { texts().size == 9 }; rest()
        assertEquals("the cursor after „Rückgängig“", old[4], texts().getOrNull(cursor()))
        compose.onNode(isFocused()).performTextReplacement("77"); rest()
        assertEquals(old.mapIndexed { i, t -> if (i == 4) "77" else t }, texts())
    }

    @Test fun freeOffer() = free("offer")
    @Test fun freeInvoice() = free("invoice")
    @Test fun freeOrder() = free("order")
    @Test fun removedOffer() = removed("offer")
    @Test fun removedInvoice() = removed("invoice")
    @Test fun removedOrder() = removed("order")
    @Test fun backAgainOffer() = backAgain("offer")
    @Test fun backAgainInvoice() = backAgain("invoice")
    @Test fun backAgainOrder() = backAgain("order")

    /** „Betrag aus Angebot berechnen …“ brings finished positions: the first is shown, the cursor is nowhere. */
    @Test fun amountFromAnOffer() {
        open("invoice") { c ->
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(advanceInvoices = true))
            val o = app.offerRepository.saveDraft(app.offerRepository.newDraft(c), listOf(OfferLineItem(offerId = 0, position = 1, description = "TEST Dach", quantity = 1.0, unit = "Stück", unitPriceNet = 1000.0, taxRateType = TaxRateType.STANDARD)))
            app.offerRepository.finalize(o)
        }
        val old = texts()
        press(button("Abschlagsrechnung")); rest()
        enter(2)
        press(button("Betrag aus Angebot berechnen …")); rest(); waitFor(hasText("Übernehmen") and hasClickAction()); tap(dialogButton("Übernehmen"))
        compose.waitUntil(20_000) { texts().size == 10 }; rest()
        picture("aus_angebot")
        assertEquals("amounts", old + "1", texts())
        assertEquals("the cursor is in no amount", -1, cursor())
        val n = compose.onAllNodes(descriptions)[9].fetchSemanticsNode()
        assertTrue("the new position is on the screen: ${n.boundsInRoot} of ${n.size}", n.boundsInRoot.height >= n.size.height - 1)
    }
}
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class PositionCursorPhone100Test : PositionCursor("phone_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class PositionCursorPhone200Test : PositionCursor("phone_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class PositionCursorTablet100Test : PositionCursor("tablet_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class PositionCursorTablet200Test : PositionCursor("tablet_200", 2f)
