/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.ausgang

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingMatch.Result
import de.chc.rechnung.ausgang.OutgoingPayments.Share
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegePaymentSource
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.verbund.BelegeMirror
import de.chc.rechnung.verbund.BelegeMoved
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val day = LocalDate.of(2026, 12, 15)

/** Linking and undoing on the real database. TEST data only. */
abstract class OutgoingDbTest {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val dao get() = app.database.outgoingDao()
    private var n = 0

    protected suspend fun line(amount: Double, payee: String = "TEST Holzhof Eiche", ref: String = "", iban: String = ""): Long =
        app.database.bankLineDao().insert(BankLine(bookingDate = day, amount = amount, counterparty = payee, reference = ref, iban = iban, dedupeKey = "TEST-${n++}", source = "CAMT"))

    protected suspend fun receipt(gross: Double, supplier: String = "TEST Birkenweg", paidWith: PaidWith = PaidWith.CARD, exportedAt: Long? = null): Long =
        app.database.expenseDao().upsert(Expense(date = day.minusDays(2), supplier = supplier, gross = gross, paidWith = paidWith.name, exportedAt = exportedAt))

    protected suspend fun invoice(total: Double?, number: String = "2026-0815", paid: Boolean = false, credit: Boolean = false, currency: String = "EUR"): Long =
        app.database.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "TEST-$number.xml", originalName = "TEST.xml", receivedAt = 0, sellerName = "TEST Holzhof Eiche",
            number = number, issueDate = day.minusDays(10), dueDate = null, grandTotal = total, currency = currency, syntax = "CII", sourceKind = "XML", isCreditNote = credit, paid = paid))

    protected fun inv(id: Long, cents: Long) = Share(Kind.RECEIVED_INVOICE, id, cents)
    protected fun rec(id: Long, cents: Long) = Share(Kind.EXPENSE, id, cents)
    protected suspend fun status(id: Long) = app.database.bankLineDao().getById(id)!!.statusEnum
    protected suspend fun paid(id: Long) = app.database.receivedInvoiceDao().getById(id)!!.paid
    protected suspend fun entry(lineId: Long) = OutgoingPayments.entries(BelegePaymentSource.payments(app), dao.links()).single { it.line.id == lineId }

    protected suspend fun refused(message: String, block: suspend () -> Unit) {
        val before = dao.links()
        val e = runCatching { block() }.exceptionOrNull()
        assertTrue("not refused: $e", e is OutgoingPayments.Refused)
        assertEquals(message, e!!.message)
        assertEquals("a refusal changes nothing", before, dao.links())
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingLinkOnceTest : OutgoingDbTest() {
    @Test fun linksOnceAndRefusesWhatDoesNotFit(): Unit = runBlocking {
        val l = line(-119.0); val i = invoice(119.0)
        List(4) { async(Dispatchers.IO) { OutgoingPayments.link(app, l, listOf(inv(i, 11900))) } }.awaitAll()
        assertEquals(1, dao.links().size)
        assertTrue(paid(i)); assertFalse(entry(l).isOpen)
        assertEquals("the match does not write the status", BankLineStatus.NEW, status(l))

        val l2 = line(-119.0); val r = receipt(50.0)
        refused("Dafür ist schon eine Zahlung zugeordnet.") { OutgoingPayments.link(app, l2, listOf(inv(i, 11900))) }
        refused("Von dieser Zahlung ist nicht mehr genug übrig.") { OutgoingPayments.link(app, l, listOf(rec(r, 5000))) }
        refused("Der Betrag muss größer als 0 sein.") { OutgoingPayments.link(app, l2, listOf(rec(r, 0))) }
        refused("Diese Zahlung gibt es nicht mehr.") { OutgoingPayments.link(app, 999, listOf(rec(r, 5000))) }
        refused("Diesen Beleg gibt es nicht mehr.") { OutgoingPayments.link(app, l2, listOf(rec(999, 5000))) }
        refused("Diese Zahlung gibt es nicht mehr.") { OutgoingPayments.link(app, line(50.0), listOf(rec(r, 5000))) } // incoming money
        refused("Dieser Rechnung kann keine Zahlung zugeordnet werden.") { OutgoingPayments.link(app, l2, listOf(inv(invoice(50.0, "G1", credit = true), 5000))) }
        refused("Dieser Rechnung kann keine Zahlung zugeordnet werden.") { OutgoingPayments.link(app, l2, listOf(inv(invoice(50.0, "U1", currency = "USD"), 5000))) }
        refused("Dieser Rechnung kann keine Zahlung zugeordnet werden.") { OutgoingPayments.link(app, l2, listOf(inv(invoice(null, "N1"), 5000))) }

        // Both or nothing: the second document fails, so the first is not linked or marked either.
        val other = invoice(20.0, "2026-0900")
        refused("Diesen Beleg gibt es nicht mehr.") { OutgoingPayments.link(app, l2, listOf(inv(other, 2000), rec(999, 5000))) }
        assertFalse(paid(other))

        OutgoingPayments.finishWithoutDocument(app, l2)
        assertFalse(entry(l2).isOpen)
        refused("Diese Zahlung ist schon erledigt.") { OutgoingPayments.link(app, l2, listOf(rec(r, 5000))) }
        OutgoingPayments.reopen(app, l2)
        assertTrue(entry(l2).isOpen)
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingPaidMarkTest : OutgoingDbTest() {
    @Test fun undoTakesBackOnlyWhatTheMatchSet(): Unit = runBlocking {
        // Two instalments: open until the sum is reached.
        val i = invoice(500.0); val a = line(-300.0); val b = line(-200.0)
        val first = OutgoingPayments.link(app, a, listOf(inv(i, 30000)))
        assertFalse(paid(i))
        val second = OutgoingPayments.link(app, b, listOf(inv(i, 20000)))
        assertTrue(paid(i))
        // Undoing the FIRST: the mark sits on the second link, but the invoice is not covered any more.
        OutgoingPayments.unlink(app, first)
        assertFalse(paid(i)); assertTrue(entry(a).isOpen)
        OutgoingPayments.link(app, a, listOf(inv(i, 30000)))
        assertTrue(paid(i))
        repeat(2) { OutgoingPayments.unlink(app, second) } // a repeat is harmless
        assertFalse(paid(i))

        // Marked by hand before: the mark stays.
        val byHand = invoice(80.0, "2026-0001", paid = true); val c = line(-80.0)
        OutgoingPayments.unlink(app, OutgoingPayments.link(app, c, listOf(inv(byHand, 8000))))
        assertTrue(paid(byHand))

        // Skonto: less paid, the user says it is settled; not suggested any more.
        val skonto = invoice(100.0, "2026-0002"); val d = line(-97.0)
        val s = OutgoingPayments.link(app, d, listOf(inv(skonto, 9700).copy(settled = true)))
        assertTrue(paid(skonto))
        assertFalse(OutgoingPayments.docs(app).single { it.kind == Kind.RECEIVED_INVOICE && it.id == skonto }.suggestable)
        // „Zuordnung lösen“ and back again: the links and the mark return, although less was paid.
        val undo = OutgoingPayments.unlinkWithUndo(app, dao.linksOfInvoice(skonto))
        assertFalse(paid(skonto))
        undo()
        assertTrue(paid(skonto)); assertFalse(entry(d).isOpen)
        OutgoingPayments.unlink(app, s) // ids of a link long gone: harmless
        assertTrue(paid(skonto))
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingCollectiveTest : OutgoingDbTest() {
    @Test fun onePaymentSeveralDocumentsAndDeletion(): Unit = runBlocking {
        val l = line(-150.0, payee = "TEST Kartenabrechnung")
        val r1 = receipt(60.5); val r2 = receipt(29.5); val i = invoice(60.0)
        OutgoingPayments.link(app, l, listOf(rec(r1, 6050), rec(r2, 2950)))
        assertEquals(6000L, entry(l).restCents); assertTrue(entry(l).isOpen)
        OutgoingPayments.link(app, l, listOf(inv(i, 6000)))
        assertFalse(entry(l).isOpen)
        // A deleted document opens the payment again; an edited one keeps its link.
        app.database.expenseDao().upsert(app.database.expenseDao().getById(r2)!!.copy(note = "TEST"))
        assertEquals(3, entry(l).links.size)
        Belege.deleteExpense(app, r1)
        assertEquals(6050L, entry(l).restCents); assertTrue(entry(l).isOpen)
        app.database.receivedInvoiceDao().delete(i)
        assertEquals(12050L, entry(l).restCents)
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingExportUnchangedTest : OutgoingDbTest() {
    @Test fun anExportedReceiptStaysExactlyTheSame(): Unit = runBlocking {
        val r = receipt(60.5, exportedAt = 1_700_000_000_000)
        val before = app.database.expenseDao().getById(r)
        val csv = Belege.expensesCsv(app.database.expenseDao().getAll())
        val i = invoice(119.0)
        val received = TaxAdvisorExport.receivedCsv(app.database.receivedInvoiceDao().getAll())
        val ids = OutgoingPayments.link(app, line(-60.5), listOf(rec(r, 6050))) + OutgoingPayments.link(app, line(-119.0), listOf(inv(i, 11900)))
        assertEquals(before, app.database.expenseDao().getById(r))
        assertEquals(csv, Belege.expensesCsv(app.database.expenseDao().getAll()))
        assertTrue(app.database.expenseDao().allCorrections().isEmpty())
        // The one agreed difference: the reminder „Bezahlt (Merker)“.
        assertEquals(received.replace(";nein;", ";ja;"), TaxAdvisorExport.receivedCsv(app.database.receivedInvoiceDao().getAll()))
        OutgoingPayments.unlink(app, ids)
        assertEquals(before, app.database.expenseDao().getById(r))
        assertEquals(received, TaxAdvisorExport.receivedCsv(app.database.receivedInvoiceDao().getAll()))
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingDocsTest : OutgoingDbTest() {
    @Test fun whatIsSuggested(): Unit = runBlocking {
        receipt(10.0, "TEST Bar", PaidWith.CASH); receipt(11.0, "TEST Privat", PaidWith.PRIVATE)
        receipt(12.0, "TEST Karte", PaidWith.CARD); receipt(13.0, "TEST Bank", PaidWith.BANK)
        invoice(14.0, "2026-0014", paid = true); invoice(15.0, "2026-0015", credit = true)
        assertEquals(setOf(1200L, 1300L, 1400L), OutgoingPayments.docs(app).filter { it.suggestable }.map { it.cents }.toSet())

        // An account becomes known through a confirmed payment, unless it serves several suppliers.
        val a = receipt(70.0, "TEST Ahorn"); OutgoingPayments.link(app, line(-70.0, "TEST X", iban = "DE00 TEST 01"), listOf(rec(a, 7000)))
        val a2 = receipt(71.0, "TEST Ahorn")
        val l = line(-71.0, "TEST X", iban = "DE00TEST01")
        fun known(id: Long) = runBlocking { OutgoingPayments.docs(app).single { it.kind == Kind.EXPENSE && it.id == id }.knownIbans }
        assertEquals(setOf("DE00TEST01"), known(a2))
        val s = OutgoingMatch.suggestAll(listOf(entry(l).asPayment()), OutgoingPayments.docs(app)).getValue(l)
        assertEquals(OutgoingMatch.Rule.AMOUNT_AND_PARTY, (s as Result.Suggestion).rule)
        val b = receipt(72.0, "TEST Buche"); OutgoingPayments.link(app, line(-72.0, "TEST X", iban = "DE00TEST01"), listOf(rec(b, 7200)))
        assertTrue(known(a2).isEmpty())
    }
}

/** Old installs whose Belege moved to the Belege app: the refresh rewrites Kontor's copy. */
@RunWith(AndroidJUnit4::class)
class OutgoingMovedBelegeTest : OutgoingDbTest() {
    @Test fun noMatchingWhileMovedAndAfterwardsItWorks(): Unit = runBlocking {
        val l = line(-60.5); val r = receipt(60.5)
        val i = invoice(119.0); val l2 = line(-119.0)
        // A link made before the move (only possible in theory).
        OutgoingPayments.link(app, l2, listOf(inv(i, 11900)))
        val part = java.io.ByteArrayOutputStream().also { BelegeTransfer.write(app.database.openHelper.writableDatabase, app.filesDir, it, tookOverAt = 777L) }.toByteArray()
        BelegeMoved.confirm(app, 777L)
        BelegeMirror.belegeApp = { "de.chc.belege" }
        BelegeMirror.openPart = { _, _ -> part.inputStream() }
        refused("Ihre Belege liegen jetzt in der App Belege & Ausgaben.") { OutgoingPayments.link(app, l, listOf(rec(r, 6050))) }

        assertTrue(BelegeMirror.refresh(app))
        assertEquals("the refresh deletes and rewrites payments, so links go: why matching is off", 0, dao.links().size)
        assertTrue("the payments themselves are still there", entry(l).isOpen && entry(l2).isOpen)

        // The real hand-back from the Belege app: one last refresh, then Kontor owns the receipts again.
        val request = org.json.JSONObject().put("batchId", "TEST-m2").put("mode", "moved").put("tookOverAt", 777L)
        val answer = de.chc.rechnung.verbund.KontorBelegeHandlers.call(app, de.chc.verbund.KontorBelegeContract.HANDBACK, request.toString(), null)
        assertFalse(answer.toString(), answer!!.getString(de.chc.verbund.KontorBelegeContract.KEY_JSON)!!.contains("\"error\""))
        assertTrue(OutgoingPayments.available(app))
        assertEquals(0, dao.links().size)
        OutgoingPayments.link(app, l, listOf(rec(r, 6050)))
        assertFalse(entry(l).isOpen)
        assertEquals(BankLineStatus.NEW, status(l))
    }
}
