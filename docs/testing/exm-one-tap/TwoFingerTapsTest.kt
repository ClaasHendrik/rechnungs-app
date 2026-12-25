/* One test per class: each form writes to Kontor's data, and the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.safety

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.withTransaction
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.CustomerEditorScreen
import de.chc.rechnung.ui.screens.ImportedInvoiceScreen
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.screens.ProductEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

abstract class TwoFingerTaps : FormAmounts() {
    protected fun inDialog(label: String) = hasText(label) and hasClickAction() and hasAnyAncestor(isDialog())
    protected fun button(label: String) = hasText(label) and hasClickAction()

    /** Both taps arrive before the page is drawn again (main thread busy for a moment). */
    protected fun twoTapsAtOnce(m: SemanticsMatcher) {
        waitFor(m)
        val tap = compose.onAllNodes(m)[0].fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { tap(); tap() }
        settle()
    }

    /** The data is busy, so saving takes a moment; the page is drawn again; is the button still there and usable for a second tap? */
    protected fun secondTapWhileSaving(m: SemanticsMatcher): Boolean {
        waitFor(m)
        var second = false
        whileBusy {
            oneTap(m); redraw()
            val again = compose.onAllNodes(m).fetchSemanticsNodes().firstOrNull()
            second = again != null && SemanticsProperties.Disabled !in again.config
            if (second) { oneTap(m); redraw() }
        }
        settle()
        println("SECOND TAP POSSIBLE WHILE SAVING: $second")
        return second
    }

    /**
     * Two real touches on the same place, both waiting when the main thread gets free again: Android hands them over one
     * right after the other, before the page is drawn again.
     */
    protected fun twoTouches(m: SemanticsMatcher) {
        waitFor(m)
        val n = compose.onAllNodes(m)[0].fetchSemanticsNode()
        val view = (n.root as androidx.compose.ui.platform.ViewRootForTest).view
        val c = n.boundsInRoot.center
        compose.runOnUiThread {
            var at = android.os.SystemClock.uptimeMillis()
            repeat(2) {
                val down = at
                for (a in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
                    val e = android.view.MotionEvent.obtain(down, at, a, c.x, c.y, 0); view.dispatchTouchEvent(e); e.recycle(); at += 60
                }
            }
        }
        settle()
    }

    protected fun oneTap(m: SemanticsMatcher) {
        val tap = compose.onAllNodes(m)[0].fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { tap() }
    }
    protected fun redraw() { repeat(5) { compose.mainClock.advanceTimeBy(200); ShadowLooper.idleMainLooper(); Thread.sleep(30) } }
    protected fun settle() { repeat(40) { compose.waitForIdle(); ShadowLooper.idleMainLooper(); Thread.sleep(50) } }

    /** Another part of the app writes for a moment (as a backup or the recurring invoices do). */
    protected fun whileBusy(block: () -> Unit) {
        val started = CompletableDeferred<Unit>(); val go = CompletableDeferred<Unit>()
        @Suppress("OPT_IN_USAGE")
        val job = GlobalScope.launch(Dispatchers.IO) { app.database.withTransaction { started.complete(Unit); go.await() } }
        runBlocking { started.await() }
        try { block() } finally { go.complete(Unit); runBlocking { job.join() } }
    }

    protected fun issued(): Long = runBlocking { val id = invoiceDraft(); app.invoiceRepository.finalize(id); id }
    protected fun payments(id: Long) = runBlocking { app.database.paymentDao().getForInvoice(id).map { it.amount } }
    protected fun invoices() = runBlocking { app.database.invoiceDao().observeAll().first() }
    protected fun numbers() = invoices().mapNotNull { it.invoiceNumber }.sorted()
    protected fun openPayment() { press("+ Zahlung erfassen"); waitForText("Betrag (€)") }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerPaymentTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        openPayment()
        twoTouches(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerOpenItemsTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) } }
        press("Zahlung erfassen"); waitForText("Betrag (€)")
        twoTouches(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerReminderTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {}) } }
        val open = hasText("erstellen …", substring = true) and hasClickAction()
        waitFor(open); oneTap(open); compose.waitForIdle()
        twoTouches(inDialog("Erstellen"))
        assertEquals("one letter, first stage", listOf(1), runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level })
    }
}

/** A new invoice that has never been stored: customer and position typed by hand. */
abstract class NewByFinger : TwoFingerTaps() {
    protected var shown = 0
    protected fun fillNew() {
        seedVat()
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = { shown++ }) } }
        press("Kunde auswählen"); waitForText("Anna Krüger", substring = true)
        press2("Anna Krüger")
        addLine()
        press("Rechnung abschließen (Nummer vergeben)")
        waitFor(inDialog("Abschließen"))
    }
    protected fun press2(label: String) { val m = hasText(label, substring = true) and hasClickAction(); waitFor(m); oneTap(m); compose.waitForIdle(); ShadowLooper.idleMainLooper() }
    protected fun addLine() {
        press("Frei")
        put("Beschreibung", "TEST Frei"); put("Menge", "2"); put("Preis netto", "10")
    }
    protected fun total() = runBlocking { invoices().filter { it.status == InvoiceStatus.FINALIZED }.sumOf { i -> app.invoiceRepository.getInvoiceWithLineItems(i.id)!!.lineItems.sumOf { it.quantity * it.unitPriceNet } } }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerNewInvoiceTest : NewByFinger() {
    @Test fun once() {
        fillNew()
        twoTouches(inDialog("Abschließen"))
        println("NUMBERS ${numbers()} INVOICES ${invoices().size} NET ${total()}")
        assertEquals("one number", 1, numbers().size); assertEquals(20.0, total(), 0.001)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerNewOfferTest : NewByFinger() {
    @Test fun once() {
        seedVat()
        compose.setContent { RechnungTheme { OfferEditorScreen(offerId = 0L, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) } }
        press("Kunde auswählen"); press2("Anna Krüger"); press("Frei")
        put("Beschreibung", "TEST Frei"); put("Menge", "2"); put("Preis netto", "10")
        press("Angebot abschließen")
        twoTouches(inDialog("Abschließen"))
        assertEquals("one offer with a number", listOf(true), runBlocking { app.database.offerDao().getAll().map { it.offerNumber != null } })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerRecurringTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.RecurringSetupPage(invoiceId = id, onDismiss = {}, onCreated = {}) } }
        val b = button("Einrichten"); waitFor(b); runCatching { compose.onAllNodes(b)[0].performScrollTo() }; compose.waitForIdle()
        twoTouches(b)
        assertEquals("one plan", 1, runBlocking { app.database.recurringInvoiceDao().observeAll().first() }.size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerDuplicateTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        val menu = androidx.compose.ui.test.hasContentDescription("Weitere Aktionen") and hasClickAction()
        waitFor(menu); oneTap(menu); compose.waitForIdle()
        twoTouches(button("Als neue Rechnung duplizieren"))
        assertEquals("the invoice and one copy", 2, invoices().size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerCustomerTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat()
        compose.setContent { RechnungTheme { CustomerEditorScreen(customerId = 0L, onDone = {}) } }
        put("Name", "TEST Neu GmbH")
        put("Straße", "TEST-Weg"); put("PLZ", "10115"); put("Ort", "Berlin")
        val none = hasText("Keine Hausnummer", substring = true) and hasClickAction(); waitFor(none); oneTap(none); compose.waitForIdle()
        val b = button("Speichern"); waitFor(b); runCatching { compose.onAllNodes(b)[0].performScrollTo() }; compose.waitForIdle()
        twoTouches(b)
        assertEquals("one customer", 1, runBlocking { app.database.customerDao().observeAll().first() }.count { it.name == "TEST Neu GmbH" })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerCustomerIncompleteTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat()
        compose.setContent { RechnungTheme { CustomerEditorScreen(customerId = 0L, onDone = {}) } }
        put("Name", "TEST Neu GmbH")
        val b = button("Unvollständig speichern"); waitFor(b); runCatching { compose.onAllNodes(b)[0].performScrollTo() }; compose.waitForIdle()
        twoTouches(b)
        assertEquals("one customer", 1, runBlocking { app.database.customerDao().observeAll().first() }.count { it.name == "TEST Neu GmbH" })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class SlowIssueStoredDraftTest : TwoFingerTaps() {
    @Test fun once() {
        seedVat(); val id = invoiceDraft()
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        press("Rechnung abschließen (Nummer vergeben)")
        secondTapWhileSaving(inDialog("Abschließen"))
        println("MESSAGE " + org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size)
        assertEquals("no message", null, org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }
}

