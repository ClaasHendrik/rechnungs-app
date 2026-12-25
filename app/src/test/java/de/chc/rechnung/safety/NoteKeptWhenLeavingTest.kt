/* One test per class: the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.InternalNoteCard
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** „Interne Notiz“: typed and the page left without „Notiz speichern“, it is stored all the same; a note nobody touched changes nothing. */
abstract class NoteKeptWhenLeaving : FormAmounts() {
    private var shown by mutableStateOf(true)
    protected val customer by lazy { runBlocking { app.database.customerDao().observeAll().first().first().id } }
    /** The note and how often it was changed. */
    protected fun check(table: String, id: Long, page: @Composable () -> Unit) {
        fun stored() = app.database.openHelper.readableDatabase.query("SELECT internalNote, internalNoteRev FROM $table WHERE id = $id").use { it.moveToFirst(); it.getString(0) to it.getInt(1) }
        fun leave() { compose.runOnUiThread { shown = false }; compose.waitForIdle() }
        fun open(text: String) {
            compose.runOnUiThread { shown = true }; compose.waitForIdle()
            waitFor(hasSetTextAction() and hasText("Notiz")); if (text.isNotEmpty()) waitFor(hasSetTextAction() and hasText(text))
        }
        compose.setContent { RechnungTheme { if (shown) page() } }
        open(""); leave(); assertEquals("only looked at", "" to 0, stored())
        open(""); note("TEST Notiz eins"); leave(); until("TEST Notiz eins" to 1) { stored() }
        open("TEST Notiz eins"); leave(); compose.waitForIdle(); assertEquals("only looked at again", "TEST Notiz eins" to 1, stored())
        open("TEST Notiz eins"); note(" TEST Notiz zwei "); press("Notiz speichern"); until("TEST Notiz zwei" to 2) { stored() }
        leave(); compose.waitForIdle(); assertEquals("stored once", "TEST Notiz zwei" to 2, stored())
        open("TEST Notiz zwei"); note(""); leave(); until("" to 3) { stored() }
        open("")
    }
    protected fun note(t: String) { val f = compose.onNode(hasSetTextAction() and hasText("Notiz")); runCatching { f.performScrollTo() }; f.performTextReplacement(t); compose.waitForIdle() }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NoteKeptInvoiceTest : NoteKeptWhenLeaving() {
    /** On an issued invoice, whose other fields are fixed: they stay as they are. */
    @Test fun invoice() {
        seedVat(); val id = invoiceDraft()
        runBlocking { app.invoiceRepository.finalize(id) }
        val before = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!! }
        check("invoices", id) { InvoicePreviewScreen(invoiceId = id, onBack = {}) }
        val now = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!! }
        assertEquals(InvoiceStatus.FINALIZED, now.invoice.status); assertEquals(before.lineItems, now.lineItems)
        assertEquals(before.invoice, now.invoice.copy(internalNote = before.invoice.internalNote, internalNoteRev = before.invoice.internalNoteRev,
            internalNoteChangedAt = before.invoice.internalNoteChangedAt, internalNoteChangedBy = before.invoice.internalNoteChangedBy))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NoteKeptOfferTest : NoteKeptWhenLeaving() {
    @Test fun offer() {
        seedVat()
        val line = OfferLineItem(offerId = 0, position = 0, description = "TEST Frei", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD)
        val id = runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(customer), listOf(line)) }
        check("offers", id) { OfferEditorScreen(offerId = id, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NoteKeptOrderTest : NoteKeptWhenLeaving() {
    @Test fun order() {
        seedVat()
        val line = OrderLineItem(orderId = 0, position = 0, description = "TEST Frei", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD)
        val id = runBlocking { app.orderRepository.save(Order(customerId = customer, orderDate = LocalDate.now()), listOf(line)) }
        check("orders", id) { OrderEditorScreen(orderId = id, onDone = {}) }
    }
}

/** The card alone: app put aside, device turned while the note is still being stored, storing failed. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NoteCardTest : NoteKeptWhenLeaving() {
    @Test fun card() {
        var stored = "TEST alt"; var writes = 0; var turned by mutableStateOf(0); var hold: CompletableDeferred<Unit>? = null; var fails = false
        val owner = object : LifecycleOwner { override val lifecycle = LifecycleRegistry(this) }
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent { RechnungTheme { CompositionLocalProvider(LocalLifecycleOwner provides owner) { key(turned) {
            InternalNoteCard(key = 1, load = { stored }, save = { hold?.await(); if (fails) error("TEST voll"); stored = it; writes++ })
        } } } }
        waitForText("TEST alt")
        note("TEST beiseite"); compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }; until("TEST beiseite" to 1) { stored to writes }
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        // Turned while the note is still on its way: the new page waits and shows the new text, not the old one.
        val gate = CompletableDeferred<Unit>(); hold = gate
        note("TEST gedreht"); compose.runOnUiThread { turned++ }; compose.waitForIdle()
        assertEquals("not the old text", 0, compose.onAllNodes(hasText("TEST beiseite")).fetchSemanticsNodes().size)
        gate.complete(Unit); hold = null; waitForText("TEST gedreht"); assertEquals("TEST gedreht" to 2, stored to writes)
        // Not stored: the text and the button stay, and the next try works.
        fails = true; note("TEST voll"); press("Notiz speichern"); waitForText("Notiz speichern"); assertEquals("TEST gedreht", stored)
        fails = false; press("Notiz speichern"); until("TEST voll" to 3) { stored to writes }
    }
}
