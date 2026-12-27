package de.chc.rechnung.safety

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.Executor

/**
 * The start page reads all payments at once, not once per invoice. Every sum, line and order stays as it was: the expected lines were written down with the code before that change.
 * TEST data only.
 */
abstract class HomeSummaryData {
    protected val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    protected val db get() = app.database
    protected val today = LocalDate.of(2026, 12, 25)
    protected var customer = 0L
    @Before fun base(): Unit = runBlocking { GuideSeed.base(app); customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }

    /** Issued on [date]: 110 € for each [qty]. */
    protected suspend fun issued(date: LocalDate, qty: Double = 1.0, vararg paid: Double): Long {
        val id = GuideSeed.draft(app, customer, qty)
        app.invoiceRepository.finalize(id, date)
        paid.forEach { app.invoiceRepository.addPayment(id, it, date.plusDays(3), "TEST") }
        return id
    }
}

@RunWith(AndroidJUnit4::class)
class HomeSummaryPaymentsTest : HomeSummaryData() {
    private suspend fun reverse(id: Long, amount: Double) = app.invoiceRepository.reversePayment(db.paymentDao().getForInvoice(id).first { it.amount == amount }, "TEST vertippt", today)
    private suspend fun remind(id: Long, level: Int, deadline: LocalDate) = db.reminderDao().upsert(Reminder(invoiceId = id, level = level, date = deadline.minusDays(10), deadline = deadline))
    private fun lines(s: HomeSummary.Summary) = buildString {
        appendLine("next ${s.nextInvoiceNumber}, year ${s.revenueThisYear}, hours ${s.openBillableMinutes}, to do ${s.todoCount}, any ${s.hasAnyData}")
        appendLine("overdue ${s.overdueAmount}"); s.overdue.forEach { appendLine("  ${it.title} | ${it.detail}") }
        appendLine("open ${s.openAmount}"); s.openInvoices.forEach { appendLine("  ${it.title} | ${it.detail}") }
        appendLine("drafts"); s.drafts.forEach { appendLine("  ${it.title} | ${it.detail}") }
        append("customers ${s.draftCustomers.map { it.title }}, orders ${s.ordersToDeliver.size}, offers ${s.offersExpiring.size}")
    }.replace('\u00A0', ' ')

    @Test fun everyLineAsBefore() = runBlocking {
        val old = LocalDate.of(2026, 10, 1)
        issued(LocalDate.of(2025, 11, 3), 2.0)                                     // last year, never paid
        issued(old, 1.0, 110.0)                                                    // paid in full
        issued(old.plusDays(1), 2.0, 100.0)                                        // paid in part
        remind(issued(old.plusDays(2), 1.0, 50.0, 0.1, 0.2), 1, today.minusDays(1)) // three parts, reminder run out
        remind(issued(old.plusDays(3)), 2, today.plusDays(5))                       // reminder still running
        issued(old.plusDays(4), 3.0, 330.0).let { reverse(it, 330.0) }              // payment reversed: open again
        issued(old.plusDays(5), 1.0, 75.0, 40.0).let { reverse(it, 40.0) }         // one of two reversed
        issued(old.plusDays(6), 1.0, 200.0)                                        // paid too much
        issued(today.minusDays(2), 1.0, 109.99)                                    // one cent open, not due yet
        app.invoiceRepository.cancelWithStornoInvoice(issued(old.plusDays(7), 4.0, 30.0), today) // cancelled with a payment on it
        GuideSeed.draft(app, customer, 5.0)
        db.customerDao().upsert(Customer(name = "TEST Entwurf", isDraft = true))
        val said = lines(HomeSummary.compute(app, today))
        assertEquals(EXPECTED, said)
    }

    private companion object { val EXPECTED = """next 2026-011, year 1210.00, hours 0, to do 8, any true
overdue 874.70
  2025-001 · TEST Maria Beispiel | seit 17.11.2025 fällig · 220,00 € · Zahlungserinnerung fällig
  2026-002 · TEST Maria Beispiel | seit 16.10.2026 fällig · 120,00 € · Zahlungserinnerung fällig
  2026-003 · TEST Maria Beispiel | seit 17.10.2026 fällig · 59,70 € · 1. Mahnung fällig
  2026-004 · TEST Maria Beispiel | seit 18.10.2026 fällig · 110,00 € · 1. Mahnung läuft bis 30.12.2026
  2026-005 · TEST Maria Beispiel | seit 19.10.2026 fällig · 330,00 € · Zahlungserinnerung fällig
  2026-006 · TEST Maria Beispiel | seit 20.10.2026 fällig · 35,00 € · Zahlungserinnerung fällig
open 874.71
  2025-001 · TEST Maria Beispiel | offen 220,00 €
  2026-002 · TEST Maria Beispiel | offen 120,00 €
  2026-003 · TEST Maria Beispiel | offen 59,70 €
  2026-004 · TEST Maria Beispiel | offen 110,00 €
  2026-005 · TEST Maria Beispiel | offen 330,00 €
  2026-006 · TEST Maria Beispiel | offen 35,00 €
  2026-008 · TEST Maria Beispiel | offen 0,01 €
drafts
  Entwurf · TEST Maria Beispiel | vom ${LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))}
customers [TEST Entwurf], orders 0, offers 0""" }
}

/** A class of its own: the database is kept between the tests of one class. */
@RunWith(AndroidJUnit4::class)
class HomeSummaryQuestionsTest : HomeSummaryData() {
    /** Counts what the database is asked. The number must not grow with the invoices. */
    private fun questions(block: suspend () -> Unit): List<String> {
        val asked = java.util.Collections.synchronizedList(ArrayList<String>())
        val field = RoomDatabase::class.java.getDeclaredField("internalOpenHelper").apply { isAccessible = true }
        val real = field.get(db) as SupportSQLiteOpenHelper
        val counting = Class.forName("androidx.room.QueryInterceptorOpenHelper").declaredConstructors.single().apply { isAccessible = true }
            .newInstance(real, Executor { it.run() }, RoomDatabase.QueryCallback { sql, _ -> asked += sql })
        field.set(db, counting)
        try { runBlocking { block() } } finally { field.set(db, real) }
        return asked.filter { it.trimStart().startsWith("SELECT", true) }
    }

    @Test fun theNumberOfQuestionsStaysTheSame() {
        fun count() = questions { HomeSummary.compute(app, today) }
        runBlocking { repeat(3) { issued(LocalDate.of(2026, 10, 1), 1.0, 10.0) } }
        val few = count()
        runBlocking { repeat(20) { issued(LocalDate.of(2026, 10, 2), 1.0, 10.0) } }
        val many = count()
        assertEquals("payments are read once", 1, many.count { "FROM payments" in it })
        assertEquals("no more questions with more invoices", few.size, many.size)
        assertEquals(23, runBlocking { HomeSummary.compute(app, today) }.openInvoices.size)
        assertEquals(23, runBlocking { db.invoiceDao().getAll() }.count { it.status == InvoiceStatus.FINALIZED })
    }
}
