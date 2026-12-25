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

// ---------------------------------------------------------------- offers, orders, customers, articles

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OfferTwoTapsTest : OneTapOneRecord() {
    @Test fun oneNumber() {
        seedVat()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            app.offerRepository.saveDraft(Offer(customerId = c, offerDate = LocalDate.now(), validUntil = LocalDate.now().plusDays(14)),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.STANDARD)))
        }
        compose.setContent { RechnungTheme { OfferEditorScreen(offerId = id, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) } }
        press("Angebot abschließen")
        twoTapsAtOnce(inDialog("Abschließen"))
        assertEquals(listOf(true), runBlocking { app.database.offerDao().getAll().map { it.offerNumber != null } })
    }
}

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

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ArticleSecondTapTest : OneTapOneRecord() {
    @Test fun oneArticle() {
        seedVat()
        compose.setContent { RechnungTheme { ProductEditorScreen(productId = 0L, onDone = {}) } }
        put("Bezeichnung", "TEST Neu"); put("Preis netto (€)", "10")
        secondTapWhileSaving(button("Speichern"))
        assertEquals("one article", 1, runBlocking { app.database.productDao().observeAll().first() }.count { it.name == "TEST Neu" })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class CustomerSecondTapTest : OneTapOneRecord() {
    @Test fun oneCustomer() {
        seedVat()
        compose.setContent { RechnungTheme { CustomerEditorScreen(customerId = 0L, onDone = {}) } }
        put("Name", "TEST Neu GmbH")
        secondTapWhileSaving(button("Unvollständig speichern"))
        assertEquals("one customer", 1, runBlocking { app.database.customerDao().observeAll().first() }.count { it.name == "TEST Neu GmbH" })
    }
}

// ---------------------------------------------------------------- reminders, old invoices, cancelling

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
class OldInvoiceTwoTapsTest : OneTapOneRecord() {
    @Test fun oneInvoice() {
        seedVat()
        val c = runBlocking { app.database.customerDao().observeAll().first().first().id }
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ImportInvoiceScreen(presetCustomerId = c, onDone = {}) } }
        put("Rechnungsnummer auf dem Original", "TEST 7"); put("Gesamtbetrag brutto", "100")
        twoTapsAtOnce(button("Importierte Rechnung speichern"))
        println("NUMBERS ${numbers()}")
        assertEquals("one old invoice, total 100,00", listOf<Double?>(100.0), invoices().map { it.importedGrossTotal })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StornoTwoTapsTest : OneTapOneRecord() {
    @Test fun oneStorno() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        val menu = androidx.compose.ui.test.hasContentDescription("Weitere Aktionen") and hasClickAction()
        waitFor(menu); oneTap(menu); compose.waitForIdle()
        press("Stornieren …")
        twoTapsAtOnce(inDialog("Stornorechnung erstellen"))
        println("NUMBERS ${numbers()}")
        assertEquals("the invoice and one Stornorechnung", 2, numbers().size)
    }
}
