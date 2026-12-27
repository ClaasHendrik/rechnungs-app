package de.chc.rechnung.round772

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** What the letters of an invoice in instalments say, word by word, as drawn on the page. n × 110 €, monthly from 18.01.2027. TEST data only. */
@RunWith(AndroidJUnit4::class)
class InstallmentLetterTextTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val due = LocalDate.of(2027, 1, 18)
    private var id = 0L; private var number = ""
    private val end = "Sollten Sie die Zahlung inzwischen veranlasst haben, betrachten Sie dieses Schreiben bitte als gegenstandslos."
    private val missing get() = "sicher ist es Ihrer Aufmerksamkeit entgangen: Für unsere Rechnung Nr. $number vom 04.01.2027 ist bis heute keine vollständige Zahlung eingegangen."

    @Before fun seed() = runBlocking { GuideSeed.base(app) }

    private fun issue(count: Int) = runBlocking {
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = "T-${System.nanoTime()}")); val day = LocalDate.of(2027, 1, 4)
        val draft = GuideSeed.draft(app, c); val i = db.invoiceDao().getById(draft)!!
        app.invoiceRepository.saveDraft(i.copy(invoiceDate = day, installmentCount = count, firstDueDate = due),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Leistung", quantity = count.toDouble(), unit = "Stück", unitPriceNet = 110.0, taxRateType = TaxRateType.STANDARD)))
        app.invoiceRepository.finalize(draft, day).let { id = it.id; number = it.invoiceNumber!! }
    }
    private fun pay(amount: Double) = runBlocking { app.invoiceRepository.addPayment(id, amount, due, "") }
    private fun letter(day: LocalDate, fee: Double = 0.0) = runBlocking { Reminders.create(app, id, day, 10, fee) }

    /** The text between greeting and amounts, its lines joined, and the lines with the amounts. */
    private fun read(r: Reminder): Pair<String, List<String>> = runBlocking {
        val words = mutableListOf<Triple<Float, Float, String>>()
        val sheet = object : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) { override fun drawText(text: String, x: Float, y: Float, paint: Paint) { words += Triple(y, x, text) } }
        val (data, before) = ReminderPdfRenderer.load(app, r); ReminderPdfRenderer.draw(sheet, r, data, before)
        val lines = words.groupBy { Math.round(it.first) }.toSortedMap().values.map { l -> l.sortedBy { it.second }.joinToString(" ") { it.third }.replace('\u00a0', ' ') }
        val from = lines.indexOf("Sehr geehrte Damen und Herren,") + 1; val to = lines.indexOfFirst { "Betrag aus Rechnung" in it }
        lines.subList(from, to).joinToString(" ") to lines.subList(to, lines.indexOfFirst { it.startsWith("Zu zahlen bis") } + 1)
    }

    @Test fun oneMissed() {
        issue(3); pay(40.0)
        val (text, sums) = read(letter(due.plusDays(1), 5.0))
        assertEquals("$missing Vereinbart ist die Zahlung in Raten. Die 1. Rate war am 18.01.2027 fällig und ist noch nicht vollständig eingegangen. " +
            "Bitte überweisen Sie den fälligen Betrag bis zum 29.01.2027. Weitere 220,00 € sind nach dem Ratenplan später fällig, die nächste Rate am 18.02.2027. $end", text)
        assertEquals(listOf("Fälliger Betrag aus Rechnung $number 70,00 €", "Mahngebühr 5,00 €", "Zu zahlen bis 29.01.2027 75,00 €"), sums)
    }

    /** All three stages, a second one missed on the way. Printed again after everything was paid: the same letters. */
    @Test fun allStages() {
        issue(3); val letters = listOf(letter(due.plusDays(1)), letter(due.plusDays(12)), letter(due.plusMonths(1).plusDays(1)))
        val plan = "Vereinbart ist die Zahlung in Raten. Die 1. Rate war am 18.01.2027 fällig und ist noch nicht vollständig eingegangen."
        val later = "Weitere 220,00 € sind nach dem Ratenplan später fällig, die nächste Rate am 18.02.2027."
        val must = listOf(
            "$missing $plan Bitte überweisen Sie den fälligen Betrag bis zum 29.01.2027. $later $end",
            "leider konnten wir trotz unserer Zahlungserinnerung vom 19.01.2027 noch keinen vollständigen Zahlungseingang für die Rechnung Nr. $number vom 04.01.2027 feststellen. $plan " +
                "Bitte überweisen Sie den fälligen Betrag bis spätestens 09.02.2027. $later $end",
            "trotz unserer Zahlungserinnerung vom 19.01.2027 und unserer 1. Mahnung vom 30.01.2027 ist die Rechnung Nr. $number vom 04.01.2027 weiterhin nicht vollständig bezahlt. " +
                "Vereinbart ist die Zahlung in Raten. Die 1. und die 2. Rate waren am 18.01.2027 und am 18.02.2027 fällig und sind noch nicht vollständig eingegangen. " +
                "Wir bitten Sie dringend, den fälligen Betrag bis spätestens 01.03.2027 zu überweisen. Sollte bis dahin keine Zahlung eingehen, behalten wir uns weitere Schritte vor. " +
                "Weitere 110,00 € sind nach dem Ratenplan später fällig, die nächste Rate am 18.03.2027. $end")
        assertEquals(must, letters.map { read(it).first })
        pay(110.0); letter(due.plusMonths(1).plusDays(12)); pay(220.0); assertEquals("the same again", must, letters.map { read(it).first })
    }

    @Test fun threeAndFiveMissed() {
        issue(3); val three = letter(due.plusMonths(2).plusDays(1))
        assertEquals("$missing Vereinbart ist die Zahlung in Raten. Die 1., die 2. und die 3. Rate waren am 18.01.2027, am 18.02.2027 und am 18.03.2027 fällig und sind noch nicht vollständig eingegangen. " +
            "Bitte überweisen Sie den fälligen Betrag bis zum 29.03.2027. $end", read(three).first)
        issue(7); pay(110.0); val five = letter(due.plusMonths(5).plusDays(1))
        assertEquals("$missing Vereinbart ist die Zahlung in Raten. Die 2. bis 6. Rate waren bis zum 18.06.2027 fällig und sind noch nicht vollständig eingegangen. " +
            "Bitte überweisen Sie den fälligen Betrag bis zum 29.06.2027. Weitere 110,00 € sind nach dem Ratenplan später fällig, die nächste Rate am 18.07.2027. $end", read(five).first)
    }

    /** The next instalment's letters name only the ones it was in itself. */
    @Test fun namesOnlyItsOwn() {
        issue(3); letter(due.plusDays(1)); letter(due.plusDays(12)); val both = letter(due.plusMonths(1).plusDays(1)); assertEquals(3, both.level)
        pay(110.0); val r = letter(due.plusMonths(1).plusDays(12)); assertEquals(2, r.level)
        assertEquals("leider konnten wir trotz unserer 2. Mahnung vom 19.02.2027 noch keinen vollständigen Zahlungseingang", read(r).first.substringBefore(" für die"))
    }

    /** The phone's clock was three months ahead at the first letter and is right again. The next ones name it, with the date that is printed on it. */
    @Test fun clockWasAhead() {
        for (old in listOf(false, true)) {
            issue(3); val ahead = letter(due.plusMonths(3)); if (old) runBlocking { db.reminderDao().upsert(ahead.copy(firstInstallment = null, laterAmount = 0.0)) }
            val second = letter(due.plusDays(12)); val third = letter(due.plusDays(24)); assertEquals(listOf(1, 2, 3), listOf(ahead.level, second.level, third.level))
            assertEquals("leider konnten wir trotz unserer Zahlungserinnerung vom 18.04.2027 noch keinen vollständigen Zahlungseingang", read(second).first.substringBefore(" für die"))
            assertEquals("trotz unserer Zahlungserinnerung vom 18.04.2027 und unserer 1. Mahnung vom 30.01.2027", read(third).first.substringBefore(" ist die"))
            assertEquals("the last one that was written", third.id, runBlocking { Reminders.stage(db.reminderDao().getForInvoice(id), de.chc.rechnung.domain.PaymentEvaluator.evaluateInvoice(db.invoiceDao().getById(id)!!, java.math.BigDecimal("330.00"), emptyList(), due.plusDays(25))).last!!.id })
        }
    }

    /** No earlier letter is there at all: nothing is referred to, in instalments or with one payment. */
    @Test fun nothingToReferTo() {
        for (count in listOf(3, 1)) {
            issue(count); val r = letter(due.plusDays(1)); fun text(level: Int) = r.copy(level = level).let { runBlocking { db.reminderDao().upsert(it) }; read(it).first }
            assertEquals("leider konnten wir noch keinen vollständigen Zahlungseingang für die Rechnung Nr. $number vom 04.01.2027 feststellen.", text(2).substringBefore(" Vereinbart").substringBefore(" Bitte"))
            assertEquals("die Rechnung Nr. $number vom 04.01.2027 ist weiterhin nicht vollständig bezahlt.", text(3).substringBefore(" Vereinbart").substringBefore(" Wir"))
        }
    }

    /** A letter from before 772 keeps its words and its amount, also when newer ones follow. */
    @Test fun fromBefore() {
        issue(3)
        val old = runBlocking { listOf(1 to 2L, 2 to 14L).map { (l, d) -> Reminder(invoiceId = id, level = l, date = due.plusDays(d), deadline = due.plusDays(d + 10), openAmount = 330.0).let { it.copy(id = db.reminderDao().upsert(it)) } } }
        fun check() {
            assertEquals("$missing Bitte überweisen Sie den offenen Betrag bis zum 30.01.2027. $end" to listOf("Offener Betrag aus Rechnung $number 330,00 €", "Zu zahlen bis 30.01.2027 330,00 €"), read(old[0]))
            assertEquals("leider konnten wir trotz unserer Zahlungserinnerung vom 20.01.2027 noch keinen vollständigen Zahlungseingang für die Rechnung Nr. $number vom 04.01.2027 feststellen. " +
                "Bitte überweisen Sie den offenen Betrag bis spätestens 11.02.2027. $end", read(old[1]).first)
        }
        check(); pay(110.0); assertEquals(1, letter(due.plusMonths(1).plusDays(1)).level); check()
    }

    @Test fun onePayment() {
        issue(1); val r = letter(due.plusDays(1))
        assertEquals("$missing Bitte überweisen Sie den offenen Betrag bis zum 29.01.2027. $end" to listOf("Offener Betrag aus Rechnung $number 110,00 €", "Zu zahlen bis 29.01.2027 110,00 €"), read(r))
    }
}
