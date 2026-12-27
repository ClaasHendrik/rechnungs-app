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
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.ImportedInvoiceScreen
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

abstract class OneTapOneRecord : FormAmounts() {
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
    /** Like [put] for a dialog, which has nothing to scroll. */
    protected fun type(label: String, value: String) {
        val f = androidx.compose.ui.test.hasSetTextAction() and hasText(label, substring = true) and hasAnyAncestor(isDialog())
        waitFor(f)
        val set = compose.onAllNodes(f)[0].fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        compose.runOnUiThread { set(androidx.compose.ui.text.AnnotatedString(value)) }; compose.waitForIdle()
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

// ---------------------------------------------------------------- payments (invoice 2 x 10,00 net, 19 % = 23,80)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaymentTwoTapsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        openPayment()
        twoTapsAtOnce(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaymentSecondTapTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        openPayment()
        secondTapWhileSaving(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaymentLeaveTest : OneTapOneRecord() {
    @Test fun keptAndLogged() {
        seedVat(); val id = issued()
        val open = mutableStateOf(true)
        compose.setContent { RechnungTheme { if (open.value) InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        openPayment()
        whileBusy { oneTap(inDialog("Speichern")); redraw(); compose.runOnUiThread { open.value = false }; redraw() }
        settle()
        assertEquals("the payment is stored although the page was left", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OpenItemsPaymentTwoTapsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) } }
        press("Zahlung erfassen"); waitForText("Betrag (€)")
        twoTapsAtOnce(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ImportedPaymentTwoTapsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat()
        val id = runBlocking {
            val c = app.database.customerDao().observeAll().first().first().id
            ImportedInvoices.create(app, c, "TEST 7", LocalDate.now(), 100.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, LocalDate.now(), null)
        }
        compose.setContent { RechnungTheme { ImportedInvoiceScreen(invoiceId = id, onBack = {}) } }
        openPayment()
        twoTapsAtOnce(inDialog("Speichern"))
        assertEquals("one payment, total 100,00", listOf(100.0), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerPaymentTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        openPayment()
        twoTouches(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerOpenItemsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) } }
        press("Zahlung erfassen"); waitForText("Betrag (€)")
        twoTouches(inDialog("Speichern"))
        assertEquals("one payment, total 23,80", listOf(23.8), payments(id))
    }
}

/** Two equal payments are two payments; one that could not be stored can be tried again, and is then stored once. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaymentAgainTest : OneTapOneRecord() {
    @Test fun failedThenStoredThenTheSameAmountAgain() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        fun sql(s: String) = runBlocking(Dispatchers.IO) { app.database.openHelper.writableDatabase.execSQL(s) }
        openPayment(); type("Betrag (€)", "10")
        sql("CREATE TRIGGER stopPayment BEFORE INSERT ON payments BEGIN SELECT RAISE(ABORT, 'stopped'); END")
        try { oneTap(inDialog("Speichern")); settle() } finally { sql("DROP TRIGGER stopPayment") }
        assertEquals(emptyList<Double>(), payments(id))
        assertEquals("Die Zahlung konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.", toast())
        oneTap(inDialog("Speichern")); settle() // the dialog and its input are still there
        assertEquals(listOf(10.0), payments(id))
        openPayment(); type("Betrag (€)", "10"); oneTap(inDialog("Speichern")); settle()
        assertEquals("the same amount on the same day is a second payment", listOf(10.0, 10.0), payments(id))
    }

    @Test fun oneKeyOnePayment(): Unit = runBlocking {
        seedVat(); val id = invoiceDraft(); app.invoiceRepository.finalize(id)
        val before = payments(id).sum()
        repeat(3) { app.invoiceRepository.addPayment(id, 5.0, LocalDate.now(), "", "TEST-p") }
        app.invoiceRepository.addPayment(id, 5.0, LocalDate.now(), "", "TEST-q")
        repeat(2) { app.invoiceRepository.addPayment(id, 5.0, LocalDate.now(), "") } // without a key as before
        assertEquals(before + 20.0, payments(id).sum(), 0.001)
    }
}

// ---------------------------------------------------------------- reminders

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ReminderTwoTapsTest : OneTapOneRecord() {
    @Test fun oneLetter() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {}) } }
        val open = hasText("erstellen …", substring = true) and hasClickAction()
        waitFor(open); oneTap(open); compose.waitForIdle()
        twoTapsAtOnce(inDialog("Erstellen"))
        assertEquals("one letter, first stage", listOf(1), runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerReminderTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {}) } }
        val open = hasText("erstellen …", substring = true) and hasClickAction()
        waitFor(open); oneTap(open); compose.waitForIdle()
        twoTouches(inDialog("Erstellen"))
        assertEquals("one letter, first stage", listOf(1), runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level })
    }
}

/** The page is left or turned while the letter is stored; the next stage is a new dialog and is still possible. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ReminderLeaveTest : OneTapOneRecord() {
    @Test fun storedOnceThenTheNextStage() {
        seedVat(); val id = issued()
        val there = mutableStateOf(true)
        compose.setContent { RechnungTheme { if (there.value) de.chc.rechnung.ui.screens.ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {}) } }
        fun levels() = runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level }.sorted()
        val open = hasText("erstellen …", substring = true) and hasClickAction()
        waitFor(open); oneTap(open); compose.waitForIdle(); waitFor(inDialog("Erstellen"))
        whileBusy { oneTap(inDialog("Erstellen")); redraw(); compose.runOnUiThread { there.value = false }; redraw() }
        settle()
        assertEquals("stored although the page was left", listOf(1), levels())
        compose.runOnUiThread { there.value = true }
        waitForText("Mahnung erstellen …", substring = true); oneTap(open); compose.waitForIdle(); waitFor(inDialog("Erstellen"))
        oneTap(inDialog("Erstellen")); settle()
        assertEquals("the next stage, once", listOf(1, 2), levels())
    }
}

// ---------------------------------------------------------------- orders

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderSecondTapTest : OneTapOneRecord() {
    @Test fun oneOrder() {
        seedVat()
        compose.setContent { RechnungTheme { OrderEditorScreen(orderId = 0L, onDone = {}) } }
        press("Kunde auswählen"); val m = hasText("Anna Krüger", substring = true) and hasClickAction()
        waitFor(m); oneTap(m); compose.waitForIdle()
        secondTapWhileSaving(button("Speichern"))
        assertEquals("one order", 1, runBlocking { app.database.orderDao().observeAll().first() }.size)
    }
}

/** The page is left while the order is stored, and one that could not be stored is offered again. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderLeaveTest : OneTapOneRecord() {
    @Test fun storedOnceAndNotOfferedAgain() {
        val visit = mutableStateOf(1); val closed = mutableStateOf(false)
        seedVat()
        compose.setContent { RechnungTheme { if (!closed.value) androidx.compose.runtime.key(visit.value) { DraftScope(persistAs = "order", storeKey = "TEST${visit.value}") {
            OrderEditorScreen(orderId = 0L, onDone = { closed.value = true }) } } } }
        press("Kunde auswählen"); val m = hasText("Anna Krüger", substring = true) and hasClickAction()
        waitFor(m); oneTap(m); compose.waitForIdle(); waitFor(button("Speichern"))
        whileBusy { oneTap(button("Speichern")); oneTap(androidx.compose.ui.test.hasContentDescription("Zurück") and hasClickAction()); redraw() }
        settle()
        assertEquals("one order", 1, runBlocking { app.database.orderDao().observeAll().first() }.size)
        compose.runOnUiThread { visit.value = 2; closed.value = false }; settle()
        assertEquals("the input is not offered again", 0, compose.onAllNodes(hasText("Weiter bearbeiten")).fetchSemanticsNodes().size)
    }
}

// ---------------------------------------------------------------- issuing an invoice

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssueTwoTapsTest : OneTapOneRecord() {
    @Test fun oneNumber() {
        seedVat(); val id = invoiceDraft()
        var shown = 0
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = { shown++ }) } }
        press("Rechnung abschließen (Nummer vergeben)")
        twoTapsAtOnce(inDialog("Abschließen"))
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size)
        assertEquals("the invoice opens", 1, shown)
    }
}

/** The number is given, the app still writes the archived copy: a second tap on „Abschließen“ in this time. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssueTapWhileArchivingTest : OneTapOneRecord() {
    @Test fun nothingHappens() {
        seedVat(); val id = invoiceDraft()
        val go = CompletableDeferred<Unit>()
        de.chc.rechnung.domain.IssuedArchive.pdfRenderer = { _, _ -> go.await(); null }
        var shown = 0
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = { shown++ }) } }
        press("Rechnung abschließen (Nummer vergeben)")
        val yes = inDialog("Abschließen")
        waitFor(yes); oneTap(yes)
        until(1) { redraw(); numbers().size }
        val still = compose.onAllNodes(yes).fetchSemanticsNodes().firstOrNull()?.let { SemanticsProperties.Disabled !in it.config } ?: false
        println("SECOND TAP POSSIBLE WHILE ARCHIVING: $still")
        if (still) { oneTap(yes); redraw() }
        go.complete(Unit); settle()
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size)
        assertEquals("the invoice opens", 1, shown)
    }
}

/** A new invoice that has never been stored: customer and position typed by hand. */
abstract class NewInvoice : OneTapOneRecord() {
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
class NewInvoiceTwoTapsTest : NewInvoice() {
    @Test fun oneNumber() {
        fillNew()
        twoTapsAtOnce(inDialog("Abschließen"))
        println("NUMBERS ${numbers()} INVOICES ${invoices().size} NET ${total()}")
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size); assertEquals(20.0, total(), 0.001)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewInvoiceSecondTapTest : NewInvoice() {
    @Test fun oneNumber() {
        fillNew()
        secondTapWhileSaving(inDialog("Abschließen"))
        println("NUMBERS ${numbers()} INVOICES ${invoices().size} NET ${total()}")
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size); assertEquals(20.0, total(), 0.001)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FingerNewInvoiceTest : NewInvoice() {
    @Test fun once() {
        fillNew()
        twoTouches(inDialog("Abschließen"))
        println("NUMBERS ${numbers()} INVOICES ${invoices().size} NET ${total()}")
        assertEquals("one number", 1, numbers().size); assertEquals(20.0, total(), 0.001)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class SlowIssueStoredDraftTest : OneTapOneRecord() {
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

/** The phone is turned while the number is given: one invoice, and the page that is there now shows it. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewInvoiceTurnTest : NewInvoice() {
    @Test fun oneNumberAndItOpens() {
        val there = mutableStateOf(true)
        seedVat()
        compose.setContent { RechnungTheme { if (there.value) DraftScope(persistAs = "invoice", storeKey = "TEST") { InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = { shown++ }) } } }
        press("Kunde auswählen"); waitForText("Anna Krüger", substring = true); press2("Anna Krüger"); addLine()
        press("Rechnung abschließen (Nummer vergeben)")
        val yes = inDialog("Abschließen"); waitFor(yes)
        var still = true
        whileBusy {
            oneTap(yes); redraw()
            compose.runOnUiThread { there.value = false }; redraw(); compose.runOnUiThread { there.value = true }; redraw()
            still = compose.onAllNodes(yes).fetchSemanticsNodes().any { SemanticsProperties.Disabled !in it.config }
            if (still) { oneTap(yes); redraw() }
        }
        settle()
        assertEquals("one invoice", 1, invoices().size); assertEquals("one number", 1, numbers().size); assertEquals(20.0, total(), 0.001)
        assertEquals("the invoice opens once", 1, shown)
        assertEquals("not usable while saving", false, still)
        assertEquals("nothing left to go on with", null, Unfinished.read(app, "invoice"))
    }
}

/** Two real invoices one after the other from the same page: same customer, same content, two forms, two invoices. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class TwoRealInvoicesTest : NewInvoice() {
    @Test fun bothAreStored() {
        val there = mutableStateOf(true)
        seedVat()
        compose.setContent { RechnungTheme { if (there.value) DraftScope(persistAs = "invoice", storeKey = "TEST") { InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = { shown++; there.value = false }) } } }
        repeat(2) { n ->
            press("Kunde auswählen"); waitForText("Anna Krüger", substring = true); press2("Anna Krüger"); addLine()
            press("Rechnung abschließen (Nummer vergeben)"); val yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes); settle()
            assertEquals(n + 1, shown)
            compose.runOnUiThread { there.value = true }; settle()
        }
        assertEquals("two invoices", 2, invoices().size); assertEquals("two numbers", 2, numbers().distinct().size); assertEquals(40.0, total(), 0.001)
    }
}

/**
 * The invoice was issued and the app closed before the form knew: the kept input is offered again, with its key. It opens the
 * invoice instead of making a second one. Changed since, a window says that the change is not stored; there is no second one either.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class KeptInputOfAnIssuedInvoiceTest : NewInvoice() {
    @Test fun opensTheInvoice() {
        val there = mutableStateOf(1)
        seedVat()
        compose.setContent { RechnungTheme { androidx.compose.runtime.key(there.value) { DraftScope(persistAs = "invoice", storeKey = "TEST${there.value}") {
            InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = { shown++ }) } } } }
        press("Kunde auswählen"); waitForText("Anna Krüger", substring = true); press2("Anna Krüger"); addLine(); settle()
        compose.waitUntil(20_000) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); Unfinished.read(app, "invoice") != null }
        val kept = Unfinished.read(app, "invoice")!!
        press("Rechnung abschließen (Nummer vergeben)"); var yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes); settle()
        assertEquals(1, shown)

        Unfinished.write(app, kept); compose.runOnUiThread { there.value = 2 }; settle()
        press("Weiter bearbeiten")
        press("Rechnung abschließen (Nummer vergeben)"); yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes); settle()
        assertEquals("Diese Rechnung ist schon abgeschlossen. Sie sehen sie jetzt so, wie sie abgeschlossen wurde.", toast())
        assertEquals("the invoice opens", 2, shown)

        Unfinished.write(app, kept); compose.runOnUiThread { there.value = 3 }; settle()
        press("Weiter bearbeiten"); put("Menge", "5")
        press("Rechnung abschließen (Nummer vergeben)"); yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes)
        waitForText("Diese Rechnung wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern.", substring = true); assertEquals("the page stays", 2, shown)
        assertEquals("one invoice", 1, invoices().size); assertEquals("as it was issued", 20.0, total(), 0.001)
    }
}

/** Below the page: the storing functions know the form by its key. */
@RunWith(AndroidJUnit4::class)
class FormKeyTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun line(price: Double) = listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Frei", quantity = 2.0, unit = "Stück", unitPriceNet = price, taxRateType = TaxRateType.STANDARD))

    @Test fun oneFormOneInvoice(): Unit = runBlocking {
        GuideSeed.base(app)
        val repo = app.invoiceRepository
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        app.database.customerDao().getById(customer)!!.let { if (it.customerNumber.isNullOrBlank()) app.database.customerDao().upsert(it.copy(customerNumber = "10099")) }
        val new = Invoice(customerId = customer, templateId = app.database.invoiceTemplateDao().getDefault()!!.id, invoiceDate = LocalDate.now())
        suspend fun all() = app.database.invoiceDao().observeAll().first()
        suspend fun net() = all().sumOf { i -> repo.getInvoiceWithLineItems(i.id)!!.lineItems.sumOf { it.quantity * it.unitPriceNet } }

        val id = repo.saveDraft(new, line(10.0), "TEST-a")
        assertEquals("the same form again, changed meanwhile", id, repo.saveDraft(new, line(15.0), "TEST-a"))
        assertEquals(1, all().size); assertEquals("the later input counts", 30.0, net(), 0.001)

        val first = repo.finalize(id)
        assertEquals("both steps again", id, repo.saveDraft(new, line(99.0), "TEST-a"))
        assertEquals(first.invoiceNumber, repo.finalize(id).invoiceNumber)
        assertEquals(1, all().size); assertEquals("an issued invoice is never written to", 30.0, net(), 0.001)

        // Two real invoices with the same content, day and amount: two forms, two numbers.
        val second = repo.finalize(repo.saveDraft(new, line(15.0), "TEST-c"))
        assertEquals("no gap and none twice", first.invoiceSeq!! + 1, second.invoiceSeq)
        assertEquals(60.0, net(), 0.001)
        // Without a key everything is as before.
        repo.saveDraft(new, line(1.0)); repo.saveDraft(new, line(1.0))
        assertEquals(4, all().size)
    }
}

/** The app is closed while the archived copy is written: the number stays, and the next start makes the copy. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ClosedWhileArchivingTest : OneTapOneRecord() {
    @Test fun theCopyIsMadeAtTheNextStart(): Unit = runBlocking {
        seedVat(); val id = invoiceDraft()
        val writing = CompletableDeferred<Unit>()
        IssuedArchive.pdfRenderer = { _, _ -> writing.complete(Unit); awaitCancellation() }
        @Suppress("OPT_IN_USAGE") val issuing = GlobalScope.launch(Dispatchers.IO) { app.invoiceRepository.finalize(id) }
        writing.await(); issuing.cancel(); issuing.join()
        val issued = app.database.invoiceDao().getById(id)!!
        assertEquals(InvoiceStatus.FINALIZED, issued.status); assertEquals(null, issued.issuedPdfSha256)

        IssuedArchive.pdfRenderer = { a, i -> EInvoiceExport.Result(de.chc.rechnung.print.InvoiceRenderDataLoader.load(a, i)!!.second, "TEST Kopie".toByteArray(), false) }
        IssuedArchive.archiveMissing(app) // what MainActivity does at every start
        val after = app.database.invoiceDao().getById(id)!!
        assertEquals("the same number", issued.invoiceNumber, after.invoiceNumber)
        assertEquals("TEST Kopie", IssuedArchive.readPdf(app, after)?.decodeToString())
    }
}
