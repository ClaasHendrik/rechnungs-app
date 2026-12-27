/* One test per class: the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.round772

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.CustomerHistoryScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Paid more than the invoice says: named, so that paid and open add up to the invoice again. Every invoice is 23,80 €. */
abstract class PaidTooMuch : InstallmentLettersCard() {
    protected fun invoice(paid: Double, on: LocalDate = LocalDate.now()): Long = runBlocking {
        val d = invoiceDraft(); app.invoiceRepository.finalize(d); if (paid > 0) app.invoiceRepository.addPayment(d, paid, on, ""); d
    }
    /** Goods taken back: quantity −1, so −23,80 €. Nobody has paid anything, or [paid]. */
    protected fun returned(paid: Double = 0.0): Long = runBlocking {
        val d = invoiceDraft(); val r = app.invoiceRepository.getInvoiceWithLineItems(d)!!
        app.invoiceRepository.saveDraft(r.invoice, r.lineItems.map { it.copy(quantity = -it.quantity) }); app.invoiceRepository.finalize(d)
        if (paid > 0) app.invoiceRepository.addPayment(d, paid, LocalDate.now(), ""); d
    }
    protected fun show(id: Long) = compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaidTooMuchPageTest : PaidTooMuch() {
    @Test fun named() { seedVat(); show(invoice(33.80)); waitForText("Vollständig bezahlt"); waitForText("Überzahlt: 10,00\u00a0€") }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaidExactlyPageTest : PaidTooMuch() {
    @Test fun notNamed() { seedVat(); show(invoice(23.80)); waitForText("Vollständig bezahlt"); settle(); assertEquals(0, count("Überzahlt")) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ReturnIsNotPaidTooMuchPageTest : PaidTooMuch() {
    @Test fun notNamed() { seedVat(); show(returned()); waitForText("-23,80", substring = true); settle(); assertEquals(0, count("Überzahlt")) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ReturnIsNotPaidTooMuchHistoryTest : PaidTooMuch() {
    /** Beside an invoice really paid too much: only that one counts. */
    @Test fun onlyTheOtherOneCounts() {
        seedVat(); val id = invoice(33.80); returned(); val c = runBlocking { app.database.invoiceDao().getById(id)!!.customerId }
        compose.setContent { RechnungTheme { CustomerHistoryScreen(c, {}, {}) } }
        waitForText("Übersicht"); waitForText("Überzahlt: 10,00\u00a0€", substring = true); settle(); assertEquals(2, count("Überzahlt"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaidTooMuchHistoryTest : PaidTooMuch() {
    /** 10,00 € too much on one, 3,80 € missing on the other: neither may hide the other. Named for the customer and at the invoice itself. */
    @Test fun namedForTheCustomerAndAtTheInvoice() {
        seedVat(); val id = invoice(33.80); invoice(20.0); val c = runBlocking { app.database.invoiceDao().getById(id)!!.customerId }
        compose.setContent { RechnungTheme { CustomerHistoryScreen(c, {}, {}) } }
        waitForText("Übersicht"); waitForText("Überzahlt: 10,00\u00a0€", substring = true); settle(); assertEquals(2, count("Überzahlt: 10,00\u00a0€")); assertEquals(1, count("Bisher bezahlt: 20,00\u00a0€"))
    }
}

@RunWith(AndroidJUnit4::class)
class PaidTooMuchCsvTest : PaidTooMuch() {
    private fun row(id: Long, end: LocalDate = LocalDate.now()): Pair<List<String>, List<String>> = runBlocking {
        val r = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        val csv = TaxAdvisorExport.invoicesCsv(listOf(TaxAdvisorExport.InvoiceBundle(r.invoice, r.lineItems, app.database.paymentDao().getForInvoice(id), app.database.customerDao().getById(r.invoice.customerId))), end)
        val l = csv.trim().split("\r\n").map { it.split(";") }; l[0] to l[1]
    }
    @Test fun lastColumn() {
        seedVat(); val many = invoice(33.80); val (head, r) = row(many)
        assertEquals("nothing before it moved", listOf("Offen", "Letzte Zahlung am", "Überzahlt"), head.takeLast(3).map { it.trim('"') })
        assertEquals(head.size, r.size); assertEquals("10,00", r.last()); assertEquals("0,00", r[r.size - 3])
        assertEquals("0,00", row(invoice(23.80)).second.last()); assertEquals("0,00", row(invoice(20.0)).second.last())
        assertEquals("only what was paid in the period, as in „Bezahlt bis“", "0,00", row(many, LocalDate.now().minusDays(1)).second.last())
        runBlocking { app.invoiceRepository.cancelWithStornoInvoice(many) }; assertEquals("cancelled: nothing open, nothing too much", "0,00", row(many).second.last())
    }
    @Test fun goodsTakenBackAreNeverPaidTooMuch() {
        seedVat()
        for (paid in listOf(0.0, 5.0)) { val r = row(returned(paid)).second; assertEquals("the total is a minus", "-23,80", r[r.size - 5]); assertEquals("0,00", r.last()) }
    }
}
