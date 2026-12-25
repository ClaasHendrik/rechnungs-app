/* One test per class where Kontor's data is needed: the app keeps its database per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.safety

import android.os.Bundle
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.ProductSource
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.AddPaymentDialog
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.rechnung.verbund.KontorLagerHandlers
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorEinkaufContract as E
import de.chc.verbund.KontorLagerContract as L
import de.chc.verbund.KontorZeitenContract as Z
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private val day = LocalDate.of(2026, 12, 5)
private val unusable = listOf(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN, 1_000_000_000.01, -2e9)
private val unusableTexts = listOf("1e999", "-1e999", "Infinity", "NaN", "1000000000.01")
private const val AMOUNT = "Der Betrag kann nicht stimmen. Bitte prüfen Sie die Zahl."

private suspend fun openInvoice(customerNumber: String): OpenInvoiceList.Entry {
    val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = customerNumber)))
    app.invoiceRepository.finalize(id)
    return OpenInvoiceList.load(app).single { it.invoiceId == id }
}
private suspend fun paid(invoiceId: Long) = app.database.paymentDao().getForInvoice(invoiceId).map { it.amount }
/** Books like the Belege app does; null = booked, else the message the user reads. */
private fun bookFromBelege(invoiceId: Long, amount: Double, lineId: Long? = null): String? {
    val answer = KontorVerbundProvider().apply { attachInfo(app, null) }.call(KontorBankContract.METHOD_BOOK_PAYMENT, null, Bundle().apply {
        lineId?.let { putLong(KontorBankContract.KEY_LINE_ID, it) }
        putLong(KontorBankContract.KEY_INVOICE_ID, invoiceId); putDouble(KontorBankContract.KEY_AMOUNT, amount); putLong(KontorBankContract.KEY_DATE, day.toEpochDay())
    })!!
    return if (answer.getBoolean(KontorBankContract.KEY_OK)) null else answer.getString(KontorBankContract.KEY_ERROR)
}

/** What the user types into an amount field. */
class TypedAmountsTest {
    @Test fun onlyUsableNumbersAreTaken() {
        for (t in listOf("1e999", "-1e999", "Infinity", "NaN", "1.000.000.000,01", "9999999999")) assertNull(t, Amounts.parse(t))
        assertEquals(mapOf("1.250" to 1250.0, "12,5" to 12.5, "-3,10 €" to -3.1, "1.000.000.000,00" to 1e9),
            listOf("1.250", "12,5", "-3,10 €", "1.000.000.000,00").associateWith { Amounts.parse(it) })
    }
}

/** Payments are never deleted, so only a usable amount may get in; the open items stay readable. */
@RunWith(AndroidJUnit4::class)
class PaymentAmountsTest {
    @Test fun unusableAmountsAreNotBooked(): Unit = runBlocking {
        GuideSeed.base(app); val a = openInvoice("10008")
        for (x in unusable) {
            assertEquals("$x", AMOUNT, runCatching { app.invoiceRepository.addPayment(a.invoiceId, x, day, "TEST") }.exceptionOrNull()?.message)
            assertTrue("$x", bookFromBelege(a.invoiceId, x) in listOf(AMOUNT, "Der Betrag muss größer als 0 sein."))
        }
        assertEquals(emptyList<Double>(), paid(a.invoiceId))
        assertEquals(a.open, OpenInvoiceList.load(app).single().open, 0.0)
        assertNull("a normal payment still works", bookFromBelege(a.invoiceId, a.open))
        assertEquals(listOf(a.open), paid(a.invoiceId))
    }
}

/** A bank line can pay an invoice in part or in full, but never with more than arrived. */
@RunWith(AndroidJUnit4::class)
class BankLineAmountTest {
    @Test fun notMoreThanTheBankLine(): Unit = runBlocking {
        GuideSeed.base(app); val a = openInvoice("10008"); val b = openInvoice("10009")
        assertTrue(a.open > 100.0)
        suspend fun line(amount: Double) = app.database.bankLineDao().insert(BankLine(bookingDate = day, amount = amount, counterparty = "TEST Maria", dedupeKey = "TEST-$amount", source = "CAMT"))
        val part = line(100.0)
        assertEquals("Der Betrag ist höher als die Zahlung auf dem Kontoauszug.", bookFromBelege(a.invoiceId, a.open, part))
        assertEquals(emptyList<Double>(), paid(a.invoiceId))
        assertNull("the whole line as part of the invoice", bookFromBelege(a.invoiceId, 100.0, part))
        assertNull("asked again: still one payment", bookFromBelege(a.invoiceId, 100.0, part))
        assertEquals(listOf(100.0), paid(a.invoiceId))
        assertNull("part of a line", bookFromBelege(b.invoiceId, 50.0, line(80.0)))
        assertNull("more than the invoice is fine", bookFromBelege(b.invoiceId, b.open + 10, line(b.open + 10)))
        assertEquals(listOf(50.0, b.open + 10), paid(b.invoiceId))
    }
}

/** Hours turned into an invoice draft. */
@RunWith(AndroidJUnit4::class)
class HoursAmountsTest {
    @Test fun unusableHoursGiveNoDraft(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val p = app.database.projectDao().upsert(Project(name = "TEST Dach", customerId = c))
        val hours = app.database.timeEntryDao().upsert(TimeEntry(projectId = p, date = day, minutes = 120))
        fun draft(quantity: String, price: String) = Z.draftResult(Z.json(KontorZeitenHandlers.call(app, Z.DRAFT_FROM_PROJECT, Z.draftRequestJson(
            Z.DraftRequest(p, "TEST Dach", c, day.toString(), day.toString(), 0, listOf(Z.Line(0, "TEST Stunden", quantity, "Std.", price, TaxRateType.STANDARD.name, null)), entryIds = listOf(hours))))))
        for (t in unusableTexts) for (r in listOf(draft(t, "50"), draft("2", t))) {
            assertFalse(t, r.ok)
            assertEquals("Eine Position ist unvollständig („TEST Stunden“).", r.error)
        }
        assertEquals(emptyList<Any>(), app.database.invoiceDao().getAll())
        assertFalse("hours stay open", app.database.timeEntryDao().getById(hours)!!.isBilled)
        assertTrue(draft("2", "50").ok)
    }
}

/** 771: Kontor cannot store the draft: a clear answer, no draft, the hours stay open, and the same request works later. */
@RunWith(AndroidJUnit4::class)
class DraftFailsTest {
    @Test fun saysSoAndKeepsTheHours(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val p = app.database.projectDao().upsert(Project(name = "TEST Dach", customerId = c))
        val hours = app.database.timeEntryDao().upsert(TimeEntry(projectId = p, date = day, minutes = 120))
        val sql = app.database.openHelper.writableDatabase
        fun draft() = Z.draftResult(Z.json(KontorZeitenHandlers.call(app, Z.DRAFT_FROM_PROJECT, Z.draftRequestJson(
            Z.DraftRequest(p, "TEST Dach", c, day.toString(), day.toString(), 0, listOf(Z.Line(0, "TEST Stunden", "2", "Std.", "50", TaxRateType.STANDARD.name, null)), entryIds = listOf(hours))),
            android.os.Bundle().apply { putString(de.chc.verbund.PendingRequests.EXTRA, "TEST-key") })))
        sql.execSQL("CREATE TRIGGER test_full BEFORE UPDATE ON time_entries BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        val r = draft()
        assertFalse(r.ok)
        assertEquals("Kontor konnte den Entwurf nicht anlegen. Bitte versuchen Sie es noch einmal.", r.error)
        assertEquals(emptyList<Any>(), app.database.invoiceDao().getAll())
        assertFalse(app.database.timeEntryDao().getById(hours)!!.isBilled)
        sql.execSQL("DROP TRIGGER test_full")
        assertTrue(draft().ok)
        assertEquals(1, app.database.invoiceDao().getAll().size)
    }
}

/** Purchasing and stock: refused with the name of the field, nothing stored. */
@RunWith(AndroidJUnit4::class)
class PurchaseAmountsTest {
    private fun error(json: String?) = E.answer(json) { it }.error

    @Test fun unusableAmountsAreNotSaved(): Unit = runBlocking {
        val db = app.database
        val s = db.customerDao().upsert(Customer(name = "TEST Ölhandel", customerNumber = "70001", contactRole = ContactRole.LIEFERANT))
        val p = db.productDao().upsert(Product(name = "TEST Kettenöl", unit = "Liter", defaultUnitPriceNet = 0.0, productUse = ProductUse.EINKAUF))
        fun kontor(method: String, json: String) = error(E.json(KontorEinkaufHandlers.call(app, method, json, null)))
        fun stock(method: String, json: String) = error(E.json(KontorLagerHandlers.call(app, method, json)))
        fun order(q: String, price: String) = E.orderJson(E.Order(0, supplierId = s, orderDate = day.toString(), lines = listOf(E.OrderLine(0, 0, p, "TEST Kettenöl", q, "Liter", price, TaxRateType.STANDARD.name))))
        fun wrong(what: String) = "$what kann nicht stimmen. Bitte prüfen Sie die Zahl."

        assertNull(kontor(E.SAVE_ORDER, order("10", "4.50")))
        assertNull(stock(L.SET_TRACKED, L.trackingJson(L.Tracking(p, true, "2"))))
        val o = db.einkaufDao().allOrders().single(); val line = db.einkaufDao().lines(o.id).single()
        for (t in unusableTexts) {
            assertEquals(wrong("Die Menge"), kontor(E.SAVE_ORDER, order(t, "4.50")))
            assertEquals(wrong("Der Preis"), kontor(E.SAVE_ORDER, order("10", t)))
            assertEquals(wrong("Die gelieferte Menge"), kontor(E.RECEIVE, E.receiptJson(E.Receipt(o.id, mapOf(line.id to t)))))
            assertEquals(wrong("Der Einkaufspreis"), kontor(E.SAVE_SOURCE, E.sourceJson(E.Source(0, p, s, "", t, "Liter", "1"))))
            assertEquals(wrong("Die Menge je Packung"), kontor(E.SAVE_SOURCE, E.sourceJson(E.Source(0, p, s, "", "4.50", "Kanister", t))))
            assertEquals(wrong("Der Mindestbestellwert"), kontor(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(s, "70001", "TEST geändert", role = "LIEFERANT", details = E.SupplierDetails(minOrderNet = t)))))
            assertEquals(wrong("Der Mindestbestand"), stock(L.SET_TRACKED, L.trackingJson(L.Tracking(p, true, t))))
            assertEquals(wrong("Der gezählte Bestand"), stock(L.CORRECT, L.correctionJson(L.Correction(p, t, "TEST gezählt"))))
        }
        assertEquals("Die Menge fehlt oder ist keine Zahl.", kontor(E.SAVE_ORDER, order("viel", "4.50")))
        assertEquals(1, db.einkaufDao().allOrders().size)
        assertEquals(0.0, db.einkaufDao().lines(o.id).single().receivedQuantity, 0.0)
        assertEquals("TEST Ölhandel", db.customerDao().getById(s)!!.name)
        assertEquals(0.0, db.lagerDao().stock(p), 0.0)

        // „Zuletzt bezahlt“ from an e-invoice, which may hold more digits than a price here.
        Einkauf.saveSource(db, ProductSource(productId = p, supplierId = s, purchasePriceNet = 4.5))
        val invoice = EInvoiceReader.read(File("src/test/resources/einvoice/ubl-xrechnung-sample.xml").readBytes())
        suspend fun lastPaid(price: String): Double? {
            Einkauf.rememberPaidPrices(db, o.id, invoice.copy(lines = listOf(invoice.lines[0].copy(name = "TEST Kettenöl", netPrice = BigDecimal(price)))), day)
            return db.einkaufDao().sourcesFor(p).single().lastPaidNet
        }
        assertEquals(4.2, lastPaid("4.20")!!, 0.0)
        assertEquals("the last usable price stays", 4.2, lastPaid("5000000000000")!!, 0.0)
    }
}

/** „Zahlung erfassen“ says what is wrong with the amount instead of offering to save it. Writes `build/guide-shots/safety/`. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class PaymentDialogAmountTest {
    @get:Rule val compose = createMainThreadComposeRule()

    @Test fun theFieldAsksForAnAmount() {
        val saved = mutableListOf<Double>()
        compose.setContent { RechnungTheme { AddPaymentDialog(openAmount = BigDecimal("185.00"), onDismiss = {}, onSave = { a, _, _, _ -> saved += a }) } }
        val field = compose.onNode(hasSetTextAction() and hasText("Betrag (€)"))
        fun hint(typed: String, expected: String) {
            field.performTextReplacement(typed); compose.waitForIdle()
            compose.onNodeWithText(expected).assertExists()
            compose.onNodeWithText("Speichern").assertIsNotEnabled()
        }
        hint("viel", "Bitte einen Betrag eingeben, z. B. 110,00")
        hint("1e999", AMOUNT)
        hint("9.999.999.999,00", AMOUNT)
        captureScreenRoboImage("build/guide-shots/safety/zahlung-betrag.png")
        field.performTextReplacement("185,00"); compose.waitForIdle()
        compose.onNodeWithText("Speichern").assertIsEnabled()
        assertEquals(emptyList<Double>(), saved)
    }
}
