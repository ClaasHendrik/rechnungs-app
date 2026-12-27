package de.chc.rechnung.safety

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.OpenItems
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Tries to break the letters of invoices in instalments: 400 made-up lives of an invoice (plans of every kind, money part by
 * part, too late, with an earlier date, taken back; letters at any time, with and without a fee), each step against a
 * calculation of its own in whole cents. After every step all letters written so far must print the same as on their day.
 */
@RunWith(AndroidJUnit4::class)
class InstallmentsBreakTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val de = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private var customer = 0L
    @Before fun seed() = runBlocking { GuideSeed.base(app); customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = "T-${System.nanoTime()}")) }

    private suspend fun issue(cents: Long, count: Int, every: InstallmentInterval, first: LocalDate): Invoice {
        val t = db.invoiceTemplateDao().getDefault()!!; val day = first.minusDays(14)
        val id = app.invoiceRepository.saveDraft(Invoice(customerId = customer, templateId = t.id, invoiceDate = day, installmentCount = count, installmentInterval = every, firstDueDate = first),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 1.0, unit = "Stück", unitPriceNet = cents / 100.0, taxRateType = TaxRateType.STANDARD)))
        return app.invoiceRepository.finalize(id, day)
    }

    // ---------------------------------------------- a calculation of its own
    private fun dates(first: LocalDate, count: Int, every: InstallmentInterval) = (0 until count).map { i -> when (every) {
        InstallmentInterval.WEEKLY -> LocalDate.ofEpochDay(first.toEpochDay() + 7L * i); InstallmentInterval.BIWEEKLY -> LocalDate.ofEpochDay(first.toEpochDay() + 14L * i)
        InstallmentInterval.MONTHLY -> { val m = YearMonth.from(first).plusMonths(i.toLong()); m.atDay(minOf(first.dayOfMonth, m.lengthOfMonth())) } } }
    private class Sent(val id: Long, val day: LocalDate, val first: Int, val covers: Set<Int>, val level: Int, val text: String)
    private fun cents(d: Double) = Math.round(d * 100)
    private fun eur(c: Long) = "%,d,%02d €".format(java.util.Locale.GERMANY, c / 100, c % 100)

    private suspend fun text(r: Reminder): String {
        val w = mutableListOf<Triple<Float, Float, String>>(); val (data, before) = ReminderPdfRenderer.load(app, r)
        ReminderPdfRenderer.draw(object : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) { override fun drawText(text: String, x: Float, y: Float, paint: Paint) { w += Triple(y, x, text) } }, r, data, before)
        return w.groupBy { Math.round(it.first) }.toSortedMap().values.joinToString("\n") { l -> l.sortedBy { it.second }.joinToString(" ") { it.third } }.replace('\u00a0', ' ')
    }

    @Test fun fourHundredLives() = runBlocking<Unit> {
        val rnd = java.util.Random(772); var letters = 0; var refusedEarly = 0; var usedUp = 0; var paidUp = 0; var turns = 0; var takenBack = 0; var fees = 0; var several = 0; var overYear = 0; val levels = IntArray(4)
        val firsts = listOf(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 30), LocalDate.of(2027, 1, 31), LocalDate.of(2028, 1, 29), LocalDate.of(2027, 3, 18))
        repeat(400) { life ->
            val count = 2 + rnd.nextInt(if (life % 10 == 0) 23 else 6); val every = InstallmentInterval.values()[rnd.nextInt(3)]; val first = firsts[rnd.nextInt(firsts.size)]
            val cents = listOf(33_000L, 100_000L, 99_999L, 12_345L, 7L * count + 1, 1_234_567L)[rnd.nextInt(6)]; val inv = issue(cents, count, every, first); val due = dates(first, count, every)
            val rate = (0 until count).map { cents / count + if (it == count - 1) cents % count else 0 }; val sent = mutableListOf<Sent>(); var paid = 0L; var day = first.minusDays(3)
            val what = "life $life: $cents ct in $count ${every.label} from $first"
            repeat(14) { step ->
                day = day.plusDays(rnd.nextInt(if (every == InstallmentInterval.MONTHLY) 20 else 7).toLong()); turns++
                fun left(): List<Long> { var m = paid; return rate.map { r -> val p = minOf(m, r); m -= p; r - p } }
                when (rnd.nextInt(5)) {
                    0 -> { val c = listOf(rate[0], rate[0] / 2 + 1, rate[0] * 2, 100L)[rnd.nextInt(4)].coerceAtMost(cents - paid); if (c > 0) { app.invoiceRepository.addPayment(inv.id, c / 100.0, day.minusDays(rnd.nextInt(40).toLong()), ""); paid += c } }
                    1 -> { val p = db.paymentDao().getForInvoice(inv.id).filter { x -> x.amount > 0 && x.reversesPaymentId == null }.firstOrNull { x -> db.paymentDao().getForInvoice(inv.id).none { it.reversesPaymentId == x.id } }
                        if (p != null && rnd.nextBoolean()) { app.invoiceRepository.reversePayment(p, "TEST", day); paid -= cents(p.amount); takenBack++ } }
                    else -> {
                        val fee = if (rnd.nextInt(3) == 0) 250L else 0L; val l = left(); val open = l.indexOfFirst { it > 0 }; val late = l.indices.filter { l[it] > 0 && due[it] < day }
                        val r = runCatching { Reminders.create(app, inv.id, day, 10, fee / 100.0) }; val at = "$what, step $step, $day, paid $paid"
                        val about = if (open < 0) emptyList() else sent.filter { open in it.covers }
                        when {
                            open < 0 -> { assertEquals(at, "Die Rechnung ist bereits bezahlt.", r.exceptionOrNull()?.message); paidUp++ }
                            late.isEmpty() -> { assertEquals(at, "Es ist noch keine Rate überfällig. Die nächste ist am ${due[open].format(de)} fällig.", r.exceptionOrNull()?.message); refusedEarly++ }
                            about.size >= 3 -> { assertEquals(at, "Es wurden bereits alle drei Stufen verschickt.", r.exceptionOrNull()?.message); usedUp++ }
                            else -> {
                                val x = r.getOrThrow(); val owed = late.sumOf { l[it] }; val later = l.sum() - owed; letters++; levels[x.level]++; if (fee > 0) fees++; if (late.size > 1) several++; if (due[late.last()].year != due[open].year) overYear++
                                assertEquals(at, listOf<Any?>(about.size + 1, owed, later, open + 1, fee, day.plusDays(10)), listOf(x.level, cents(x.openAmount), cents(x.laterAmount), x.firstInstallment, cents(x.fee), x.deadline))
                                val t = text(x); val flat = t.replace("\n", " ")
                                // The amounts asked for, each missed date (up to three), what follows and when, and only letters about this instalment are named.
                                assertTrue("$at\n$t", "Fälliger Betrag aus Rechnung ${inv.invoiceNumber} ${eur(owed)}" in t && "Zu zahlen bis ${day.plusDays(10).format(de)} ${eur(owed + fee)}" in t && ("Mahngebühr" in t) == (fee > 0))
                                if (late.size < 4) late.forEach { assertTrue("$at\n$t", "am ${due[it].format(de)}" in flat && Regex("[Dd]ie ${it + 1}\\.") in flat) } else assertTrue("$at\n$t", "Die ${open + 1}. bis ${late.last() + 1}. Rate waren bis zum ${due[late.last()].format(de)} fällig" in flat)
                                assertEquals("$at\n$t", if (later > 0) listOf("Weitere ${eur(later)} sind nach dem Ratenplan später fällig, die nächste Rate am ${due[late.last() + 1].format(de)}.") else emptyList<String>(), Regex("Weitere .*?€ sind .*?\\d{4}\\.").findAll(flat).map { it.value }.toList())
                                assertEquals("$at\n$t", about.map { it.day.format(de) }, Regex("(?:Zahlungserinnerung|Mahnung) vom (\\d\\d\\.\\d\\d\\.\\d{4})").findAll(flat).map { it.groupValues[1] }.toList())
                                assertTrue("two spaces or an empty place: $t", "  " !in flat && "unserer noch" !in flat)
                                sent += Sent(x.id, day, open, late.toSet() + (open..late.last()).toSet(), x.level, t)
                            }
                        }
                    }
                }
                if (step % 5 == 4) sent.forEach { s -> assertEquals("$what: letter of ${s.day} printed again on $day", s.text, text(db.reminderDao().getById(s.id)!!)) }
            }
            // The start page and „Offene Posten“ say the same as the next letter.
            val l = run { var m = paid; rate.map { r -> val p = minOf(m, r); m -= p; r - p } }; val open = l.indexOfFirst { it > 0 }; val owed = l.indices.sumOf { if (due[it] < day) l[it] else 0L }; val home = HomeSummary.compute(app, day).overdue.firstOrNull { it.id == inv.id }?.detail?.replace('\u00a0', ' ')
            if (owed == 0L) assertEquals(what, null, home) else {
                val about = sent.filter { open in it.covers }; val last = about.lastOrNull(); val running = last != null && !last.day.plusDays(10).isBefore(day)
                val must = when { running && about.size < 4 -> "läuft bis"; about.size >= 3 -> "alle Mahnstufen verschickt"; else -> "${listOf("Zahlungserinnerung", "1. Mahnung", "2. Mahnung")[about.size]} fällig" }
                assertTrue("$what on $day: $home, must be ${eur(owed)} … $must", home != null && eur(owed) in home && "seit ${due[open].format(de)}" in home && must in home) }
            // Out of the way of the next one.
            if (cents - paid > 0) app.invoiceRepository.addPayment(inv.id, (cents - paid) / 100.0, day, "")
            sent.forEach { s -> assertEquals("$what: letter of ${s.day} after everything was paid", s.text, text(db.reminderDao().getById(s.id)!!)) }
        }
        println("ZZ 400 lives, $turns steps: $letters letters (stages ${levels.drop(1)}, $fees with a fee, $several about more than one instalment, $overYear over the turn of a year), refused: $refusedEarly nothing overdue, $usedUp all three sent, $paidUp paid; $takenBack payments taken back")
    }

    /** Eight at once: the same form makes one letter; the stage never goes past three and none is there twice. */
    @Test fun atTheSameMoment() = runBlocking<Unit> {
        val a = issue(33_000, 3, InstallmentInterval.MONTHLY, LocalDate.of(2026, 12, 31)); val day = LocalDate.of(2027, 1, 5)
        val same = (1..8).map { async(Dispatchers.IO) { Reminders.create(app, a.id, day, 10, 0.0, "TEST form") } }.awaitAll(); assertEquals(1, same.map { it.id }.distinct().size); assertEquals(1, db.reminderDao().getForInvoice(a.id).size)
        val r = (1..8).map { async(Dispatchers.IO) { runCatching { Reminders.create(app, a.id, day.plusDays(1), 10, 0.0) } } }.awaitAll(); assertEquals(2, r.count { it.isSuccess }); assertEquals(listOf(1, 2, 3), db.reminderDao().getForInvoice(a.id).map { it.level })
    }

    /** The phone's clock was a year ahead when the first letter was written, and is right again now. */
    @Test fun clockWasAhead() = runBlocking<Unit> {
        val a = issue(33_000, 3, InstallmentInterval.MONTHLY, LocalDate.of(2027, 1, 31)); Reminders.create(app, a.id, LocalDate.of(2028, 2, 3), 10, 0.0)
        val r = Reminders.create(app, a.id, LocalDate.of(2027, 2, 3), 10, 0.0); println("ZZ clock was ahead: ${r.level} ${r.title}: " + text(r).lines().first { "leider" in it || "sicher ist" in it || "trotz" in it })
    }

    /** Letters of 771 before the first instalment was due, then new ones. */
    @Test fun oldLetterBeforeItWasDue() = runBlocking<Unit> {
        val first = LocalDate.of(2027, 1, 31); val a = issue(33_000, 3, InstallmentInterval.MONTHLY, first)
        for ((l, d) in listOf(1 to first.minusDays(5), 2 to first.plusDays(6))) db.reminderDao().upsert(Reminder(invoiceId = a.id, level = l, date = d, deadline = d.plusDays(10), openAmount = 330.0))
        val r = Reminders.create(app, a.id, first.plusDays(20), 10, 0.0); println("ZZ after two letters of 771, the first before the due date: ${r.level} ${r.title}: " + text(r).lines().first { "leider" in it || "sicher ist" in it || "trotz" in it })
    }
}

/** On the invoice's own page: „Erstellen“ tapped twice at once makes one letter, and the list shows it with what is due. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp-xxhdpi")
class InstallmentsTwoTapsBreakTest : OneTapOneRecord() {
    @Test fun oneLetter() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext(); val today = LocalDate.now(); seedVat()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = "T-${System.nanoTime()}")); val day = today.minusDays(50)
            val i = app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = app.database.invoiceTemplateDao().getDefault()!!.id, invoiceDate = day, installmentCount = 3, installmentInterval = InstallmentInterval.MONTHLY, firstDueDate = today.minusDays(5)),
                listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 3.0, unit = "Stück", unitPriceNet = 100.0, taxRateType = TaxRateType.ZERO)))
            app.invoiceRepository.finalize(i, day).id }
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.InvoicePreviewScreen(id, {}) } }
        val open = androidx.compose.ui.test.hasText("Zahlungserinnerung erstellen …") and androidx.compose.ui.test.hasClickAction()
        waitFor(open); oneTap(open); compose.waitForIdle(); twoTapsAtOnce(inDialog("Erstellen")); settle()
        val l = runBlocking { app.database.reminderDao().getForInvoice(id) }; assertEquals(listOf(listOf<Any?>(1, 1, 100.0, 200.0)), l.map { listOf(it.level, it.firstInstallment, it.openAmount, it.laterAmount) })
        waitForText("1. Mahnung erstellen …"); waitForText("fällig 100,00", substring = true)
    }
}
