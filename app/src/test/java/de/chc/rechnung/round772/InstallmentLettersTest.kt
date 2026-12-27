package de.chc.rechnung.round772

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.OpenItems
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Reminder letters of an invoice in instalments: only what is due is asked for, and each instalment starts with the friendly letter.
 * 330 €, in 3 × 110 € on [due] and one and two months later. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class InstallmentLettersTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val issuedOn = LocalDate.of(2027, 1, 4)
    private val due = LocalDate.of(2027, 1, 18)
    private val de = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private var id = 0L
    private val friendly = "Zahlungserinnerung"

    @Before fun seed() = runBlocking { GuideSeed.base(app); id = issue(3) }

    private suspend fun issue(count: Int): Long {
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = "T-${System.nanoTime()}"))
        val draft = GuideSeed.draft(app, c); val i = db.invoiceDao().getById(draft)!!
        app.invoiceRepository.saveDraft(i.copy(invoiceDate = issuedOn, installmentCount = count, firstDueDate = due),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Leistung", quantity = 1.0, unit = "Stück", unitPriceNet = 330.0, taxRateType = TaxRateType.STANDARD)))
        return app.invoiceRepository.finalize(draft, issuedOn).id
    }
    private suspend fun pay(amount: Double, on: LocalDate = due) = app.invoiceRepository.addPayment(id, amount, on, "")
    private suspend fun letter(day: LocalDate) = Reminders.create(app, id, day, 10, 0.0)
    private fun about(r: Reminder) = r.firstInstallment to r.laterAmount
    private suspend fun refused(day: LocalDate) = runCatching { letter(day) }.exceptionOrNull()?.message
    private suspend fun home(day: LocalDate) = HomeSummary.compute(app, day).overdue.firstOrNull { it.id == id }?.detail?.replace('\u00a0', ' ')
    private suspend fun last(day: LocalDate) = OpenItems.compute(db.invoiceDao().getAll(), db.invoiceLineItemDao().getAll(), db.paymentDao().observeAll().first(), db.reminderDao().getAll(), emptyMap(), day)
        .all.first { it.invoice.id == id }.lastReminder?.title
    /** The start page announces exactly the letter that is made then. */
    private suspend fun next(day: LocalDate): Reminder {
        val said = home(day)!!.substringAfterLast(" · ")
        return letter(day).also { assertEquals("${it.title} fällig", said); assertEquals("the page asks for the same amount", it.openAmount, home(day)!!.substringAfter(" · ").substringBefore(" €").replace(",", ".").toDouble(), 0.0) }
    }

    @Test fun onlyWhatIsDue() = runBlocking {
        pay(40.0); val r = next(due.plusDays(1))
        assertEquals(friendly, r.title); assertEquals("70 € of the first are missing", 70.0, r.openAmount, 0.0); assertEquals(1 to 220.0, about(r))
        assertEquals("the same letter from the data", r, db.reminderDao().getById(r.id))
        assertEquals("seit 18.01.2027 fällig · 70,00 € · Zahlungserinnerung läuft bis ${r.deadline.format(de)}", home(due.plusDays(1)))
    }

    @Test fun nothingDueYet() = runBlocking {
        assertEquals("Es ist noch keine Rate überfällig. Die nächste ist am 18.01.2027 fällig.", refused(due))
        pay(110.0); assertEquals("Es ist noch keine Rate überfällig. Die nächste ist am 18.02.2027 fällig.", refused(due.plusDays(20)))
        assertEquals(emptyList<Reminder>(), db.reminderDao().getForInvoice(id))
        pay(220.0); assertEquals("Die Rechnung ist bereits bezahlt.", refused(due.plusDays(90)))
    }

    /** The first one had two letters and is paid: the second one starts in a friendly way again. */
    @Test fun eachStartsFriendly() = runBlocking {
        assertEquals(friendly, next(due.plusDays(1)).title); assertEquals("1. Mahnung", next(due.plusDays(12)).title); assertEquals("1. Mahnung", last(due.plusDays(12)))
        pay(110.0); val day = due.plusMonths(1).plusDays(1)
        assertEquals(null, last(day)); val r = next(day); assertEquals(friendly, r.title); assertEquals(110.0, r.openAmount, 0.0); assertEquals(2 to 110.0, about(r)); assertEquals(friendly, last(day))
    }

    /** Both are missed: one letter, stage of the oldest. When the first is paid, the second goes on from the letters it was in itself. */
    @Test fun oneLetterForAllThatIsMissed() = runBlocking {
        next(due.plusDays(1)); next(due.plusDays(12)); val day = due.plusMonths(1).plusDays(1)
        val both = next(day); assertEquals("2. Mahnung", both.title); assertEquals(220.0, both.openAmount, 0.0); assertEquals(1 to 110.0, about(both))
        assertEquals("Es wurden bereits alle drei Stufen verschickt.", refused(day.plusDays(11))); assertEquals("alle Mahnstufen verschickt", home(day.plusDays(11))!!.substringAfterLast(" · "))
        pay(110.0); val second = next(day.plusDays(11)); assertEquals("was in one letter", "1. Mahnung", second.title); assertEquals(110.0, second.openAmount, 0.0)
    }

    /** The payment was a mistake: the first instalment goes on from its own letters, those for the second one don't count. */
    @Test fun paymentCancelled() = runBlocking {
        next(due.plusDays(1)); pay(110.0); val day = due.plusMonths(1).plusDays(1); assertEquals(friendly, next(day).title)
        app.invoiceRepository.reversePayment(db.paymentDao().getForInvoice(id).single(), "TEST Irrtum", day)
        assertEquals(friendly, last(day.plusDays(11))); val r = next(day.plusDays(11)); assertEquals("1. Mahnung", r.title); assertEquals(220.0, r.openAmount, 0.0)
    }

    /** A letter from before 772 names no instalment: it counts for those that were due before its date. */
    @Test fun lettersFromBefore() = runBlocking {
        db.reminderDao().upsert(Reminder(invoiceId = id, level = 1, date = due.plusDays(2), deadline = due.plusDays(12), openAmount = 330.0))
        assertEquals("1. Mahnung", next(due.plusDays(13)).title)
        pay(110.0); assertEquals(friendly, next(due.plusMonths(1).plusDays(1)).title)
    }

    /** One payment: exactly as before, a letter before the due date included. */
    @Test fun onePayment() = runBlocking {
        id = issue(1); pay(30.0); val r = letter(issuedOn)
        assertEquals(friendly, r.title); assertEquals(300.0, r.openAmount, 0.0); assertEquals(null to 0.0, about(r))
        assertEquals("1. Mahnung", next(due.plusDays(1)).title); assertEquals("2. Mahnung", next(due.plusDays(15)).title)
        assertEquals("Es wurden bereits alle drei Stufen verschickt.", refused(due.plusDays(30))); assertEquals(null, Reminders.nextLevel(app, id))
    }
}
