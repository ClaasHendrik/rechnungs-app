package de.chc.rechnung.round772

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InstallmentInterval
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AdvanceInvoices
import de.chc.rechnung.domain.HandoverCheck
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.OpenItems
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.load.TenYearData
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.ReminderPdfRenderer
import de.chc.rechnung.ui.screens.CustomerHistoryScreen
import de.chc.rechnung.ui.screens.CustomersScreen
import de.chc.rechnung.ui.screens.HomeScreen
import de.chc.rechnung.ui.screens.InvoicesScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.screens.PaymentsCard
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipFile

/**
 * Interface rule 23: a total and its parts always match, on every page, letter and file. The amounts are read where a user
 * reads them; what they must be is worked out here, in whole cents, without the app's own calculation.
 *
 * The pages always show the real current day, so the invoices are laid around it: every kind of plan is there before its
 * first due date, on a due day, the day after, between two instalments and after the last one. The calculation behind the
 * pages is asked for later days as well. One line per kind of difference, with the number of invoices and one example.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
class AmountsAgreeEverywhereTest {
    @get:Rule val rule = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.now()
    private val de = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    // ------------------------------------------------------------ what must be there

    private class Rate(val date: LocalDate, val cents: Long)

    private inner class Want(val id: Long, val number: String, val customer: Long, val gross: Long, val paid: Long, val rates: List<Rate>,
                             val live: Boolean = true, val imported: Boolean = false, val letters: List<Pair<Int, LocalDate>> = emptyList(), val nextLetter: Int = 1) {
        /** All were written 14 days before the first due date, or before today if that lies ahead (the ten years as they are). */
        val issued: LocalDate get() = if (id in planned) minOf(today, rates[0].date).minusDays(14) else rates[0].date.minusDays(14)
        val open get() = if (live) (gross - paid).coerceAtLeast(0) else 0
        val overpaid get() = (paid - gross).coerceAtLeast(0)
        /** What is still open of each instalment; money goes to the oldest first. */
        val left: List<Long> = run { var m = paid; rates.map { r -> val p = minOf(m, r.cents).coerceAtLeast(0); m -= p; r.cents - p } }
        fun overdue(day: LocalDate) = if (!live) 0 else rates.indices.sumOf { if (rates[it].date.isBefore(day)) left[it] else 0L }
        fun oldestOpen() = rates[left.indexOfFirst { it > 0 }].date
        override fun toString() = "$number: ${eur(gross)}, ${rates.size} × from ${rates.first().date.format(de)}, paid ${eur(paid)}"
    }

    private fun eur(c: Long) = (if (c < 0) "-" else "") + "%,d".format(java.util.Locale.GERMANY, Math.abs(c) / 100) + ",%02d €".format(Math.abs(c) % 100)
    private val amount = Regex("(-?)(\\d{1,3}(?:\\.\\d{3})+|\\d+),(\\d{2})(?!\\d)")
    private fun cents(m: MatchResult) = (m.groupValues[2].replace(".", "").toLong() * 100 + m.groupValues[3].toLong()) * if (m.groupValues[1] == "-") -1 else 1
    /** Every amount with „€“ in [text]. */
    private fun euros(text: String) = Regex(amount.pattern + "[\\s\u00a0\u202f]*€").findAll(text).map(::cents).toList()
    private fun after(text: String, label: String): Long? = text.indexOf(label).takeIf { it >= 0 }?.let { euros(text.substring(it + label.length)).firstOrNull() }
    private fun plain(d: Double) = BigDecimal.valueOf(d).movePointRight(2).longValueExact()
    private fun plain(d: BigDecimal) = d.movePointRight(2).longValueExact()

    // ------------------------------------------------------------ differences

    private class Kind(var count: Int = 0, var of: Int = 0, var example: String = "")
    private val kinds = linkedMapOf<String, Kind>()
    private fun check(kind: String, w: Any, shown: Any?, must: Any?) {
        val k = kinds.getOrPut(kind) { Kind() }; k.of++
        if (shown == must) return
        fun s(v: Any?) = when (v) { is Long -> eur(v); is List<*> -> v.joinToString(" + ", "[", "]") { if (it is Long) eur(it) else "$it" }; null -> "nothing"; else -> "$v" }
        if (k.count++ == 0) k.example = "$w; shown ${s(shown)}, must be ${s(must)}"
    }

    // ------------------------------------------------------------ data

    private var nr = 0
    private val wants = mutableListOf<Want>()
    private val planned by lazy { wants.map { it.id }.toSet() }
    private var template = 0L

    private fun half(num: Long, den: Long) = if (num >= 0) (2 * num + den) / (2 * den) else -((-2 * num + den) / (2 * den))
    private class Line(val qty: Int, val cents: Long, val rate: TaxRateType)
    private fun percent(r: TaxRateType) = when (r) { TaxRateType.STANDARD -> 19L; TaxRateType.REDUCED -> 7L; else -> 0L }
    /** Line sums per rate, less the discount, plus tax, each rounded to the cent. „Endpreise“: the price with tax is fixed. */
    private fun grossOf(lines: List<Line>, small: Boolean, discount: Int, endPrices: Boolean) = lines.groupBy { it.rate }.entries.sumOf { (rate, l) ->
        val p = if (small) 0L else percent(rate)
        if (endPrices && !small) half(l.sumOf { it.qty * half(it.cents * (100 + p), 100) } * (100 - discount), 100)
        else half(l.sumOf { it.qty * it.cents } * (100 - discount), 100).let { it + half(it * p, 100) }
    }

    private fun dates(interval: InstallmentInterval, first: LocalDate, n: Int) = (0 until n).map { i ->
        when (interval) {
            InstallmentInterval.WEEKLY -> LocalDate.ofEpochDay(first.toEpochDay() + 7L * i)
            InstallmentInterval.BIWEEKLY -> LocalDate.ofEpochDay(first.toEpochDay() + 14L * i)
            InstallmentInterval.MONTHLY -> { val m = first.year * 12 + first.monthValue - 1 + i; val s = LocalDate.of(m / 12, m % 12 + 1, 1); s.withDayOfMonth(minOf(first.dayOfMonth, s.lengthOfMonth())) }
        }
    }
    private fun rates(gross: Long, dates: List<LocalDate>) = dates.mapIndexed { i, d -> Rate(d, gross / dates.size + if (i == dates.size - 1) gross % dates.size else 0) }

    private val shapes = listOf(
        Triple(listOf(Line(1, 33_000, TaxRateType.STANDARD)), true, 0), Triple(listOf(Line(3, 12_345, TaxRateType.STANDARD), Line(1, 9_99, TaxRateType.REDUCED)), false, 0),
        Triple(listOf(Line(7, 4_449, TaxRateType.STANDARD), Line(2, 1_005, TaxRateType.STANDARD)), true, 10), Triple(listOf(Line(3, 33_333, TaxRateType.REDUCED), Line(1, 5_001, TaxRateType.STANDARD)), false, 15),
        Triple(listOf(Line(11, 7_563, TaxRateType.REDUCED)), false, 0), Triple(listOf(Line(1, 123_456, TaxRateType.STANDARD), Line(1, 100, TaxRateType.ZERO)), false, 5))

    private suspend fun store(customer: Long, lines: List<Line>, small: Boolean, discount: Int, endPrices: Boolean, plan: List<LocalDate>, interval: InstallmentInterval,
                              pays: List<Long>, reversed: Int = -1, change: (Invoice) -> Invoice = { it }, more: List<InvoiceLineItem> = emptyList(), moreCents: Long = 0): Want {
        val db = app.database; val number = "T%04d".format(++nr)
        val draft = change(Invoice(customerId = customer, templateId = template, invoiceNumber = null, invoiceDate = minOf(today, plan.first()).minusDays(14), performanceDate = minOf(today, plan.first()).minusDays(14),
            kleinunternehmerAtIssue = small, discountPercent = discount, installmentCount = plan.size, installmentInterval = interval, firstDueDate = plan.first()))
        val id = db.invoiceDao().upsert(draft)
        db.invoiceLineItemDao().upsertAll(lines.mapIndexed { i, l -> InvoiceLineItem(invoiceId = id, position = i, description = "TEST Leistung ${i + 1}", quantity = l.qty.toDouble(), unit = "Std.",
            unitPriceNet = l.cents / 100.0, taxRateType = l.rate, grossPricing = endPrices) } + more.mapIndexed { i, l -> l.copy(invoiceId = id, position = lines.size + i) })
        db.invoiceDao().upsert(draft.copy(id = id, invoiceNumber = number, invoiceYear = draft.invoiceDate.year, invoiceSeq = 20_000 + nr, status = InvoiceStatus.FINALIZED))
        val day = minOf(today, plan.first())
        pays.forEachIndexed { i, c -> app.invoiceRepository.addPayment(id, c / 100.0, day, "")
            if (i == reversed) app.invoiceRepository.reversePayment(db.paymentDao().getForInvoice(id).last(), "TEST doppelt", today) }
        val gross = grossOf(lines, small, discount, endPrices) + moreCents
        return Want(id, number, customer, gross, pays.filterIndexed { i, _ -> i != reversed }.sum(), rates(gross, plan)).also { wants += it }
    }

    private suspend fun customer(i: Int) = GuideSeed.addCustomer(app, Customer(customerNumber = "${30000 + i}", name = "TEST Raten %02d".format(i), street = "Testweg", houseNumber = "$i", postalCode = "67471", city = "Elmstein"))

    /** The first due date so that instalment [k] was due [ago] days before today (or as near as the calendar allows, on the same side). */
    private fun first(interval: InstallmentInterval, monthEnd: Boolean, k: Int, ago: Long): LocalDate {
        val aim = today.minusDays(ago)
        return (-900L..70L).map { today.plusDays(it) }.filter { !monthEnd || it.dayOfMonth == it.lengthOfMonth() }
            .map { it to dates(interval, it, k + 1)[k] }.filter { (_, d) -> if (ago > 0) !d.isAfter(aim) else !d.isBefore(aim) }
            .minBy { (_, d) -> Math.abs(d.toEpochDay() - aim.toEpochDay()) }.first
    }

    private suspend fun fill() {
        val none = InstallmentInterval.MONTHLY; val db = app.database
        val plans = listOf(Triple(1, none, false), Triple(3, InstallmentInterval.WEEKLY, false), Triple(4, InstallmentInterval.BIWEEKLY, false), Triple(3, InstallmentInterval.MONTHLY, false), Triple(6, InstallmentInterval.MONTHLY, true))
        var turn = 0
        for ((p, plan) in plans.withIndex()) for (phase in 0..4) {
            val (n, interval, monthEnd) = plan; val c = customer(p * 5 + phase + 1)
            val f = when (phase) { 0 -> first(interval, monthEnd, 0, -3); 1 -> first(interval, monthEnd, 0, 0); 2 -> first(interval, monthEnd, 0, 1); 3 -> first(interval, monthEnd, if (n > 1) 1 else 0, 3); else -> first(interval, monthEnd, n - 1, 5) }
            for (pay in 0..6) {
                val (lines, small, discount) = shapes[turn % shapes.size]; val end = turn % 7 == 4; turn++
                val g = grossOf(lines, small, discount, end); val r = g / n
                val pays = when (pay) { 0 -> emptyList(); 1 -> listOf(r / 3); 2 -> listOf(r); 3 -> listOf(r / 2, r); 4 -> listOf(g); 5 -> listOf(g, 1_000L); else -> listOf(r / 4, r) }
                store(c, lines, small, discount, end, dates(interval, f, n), interval, pays, if (pay == 6) 1 else -1)
            }
        }
        // As found on the phone: 3 × 110 €, two of them due, 100 € paid.
        val special = customer(40); val m = listOf(Line(1, 33_000, TaxRateType.STANDARD))
        store(special, m, true, 0, false, dates(none, first(none, false, 1, 3), 3), none, listOf(10_000))
        store(special, m, true, 0, false, dates(InstallmentInterval.WEEKLY, today.minusDays(50), 24), InstallmentInterval.WEEKLY, listOf(5_000))
        store(special, m, true, 0, false, dates(none, first(none, false, 2, 9), 8), none, emptyList())
        // The first instalment was reminded and then paid, now the second one is missed: starts again with the friendly letter. Same instalment still open: goes on.
        for (paidSince in listOf(true, false)) {
            val w = store(special, m, true, 0, false, dates(none, first(none, false, 1, 12), 3), none, if (paidSince) listOf(11_000) else emptyList())
            db.reminderDao().upsert(Reminder(invoiceId = w.id, level = 1, date = w.rates[0].date.plusDays(3), deadline = w.rates[0].date.plusDays(13), openAmount = 110.0))
            wants[wants.size - 1] = Want(w.id, w.number, w.customer, w.gross, w.paid, w.rates, letters = listOf(1 to w.rates[0].date), nextLetter = if (paidSince) 1 else 2)
        }
        // Cancelled: nothing open any more, with and without instalments and money received.
        for ((n, pay) in listOf(1 to 0L, 3 to 0L, 3 to 11_000L)) {
            val w = store(special, m, true, 0, false, dates(none, first(none, false, 0, 20), n), none, listOf(pay).filter { it > 0 })
            app.invoiceRepository.cancelWithStornoInvoice(w.id, today)
            wants[wants.size - 1] = Want(w.id, w.number, w.customer, w.gross, w.paid, w.rates, live = false)
        }
        // Partial invoices and the final one that deducts them; the final one in instalments, too.
        for (small in listOf(true, false)) {
            val c = customer(if (small) 41 else 42); val day = listOf(today.minusDays(20)); val job = listOf(Line(1, 300_000, TaxRateType.STANDARD), Line(2, 10_010, TaxRateType.REDUCED))
            fun partial(no: Int, of: Long?) = { i: Invoice -> i.copy(invoiceKind = InvoiceKind.PARTIAL, partialNo = no, advanceGroupId = of, advanceLabel = "TEST Bad") }
            val a = store(c, listOf(Line(1, 100_033, TaxRateType.STANDARD)), small, 0, false, day, none, listOf(50_000), change = partial(1, null))
            val b = store(c, listOf(Line(1, 50_000, TaxRateType.STANDARD), Line(1, 7_777, TaxRateType.REDUCED)), small, 0, false, day, none, emptyList(), change = partial(2, a.id))
            val x = store(c, listOf(Line(1, 99_900, TaxRateType.STANDARD)), small, 0, false, day, none, emptyList(), change = partial(3, a.id))
            app.invoiceRepository.cancelWithStornoInvoice(x.id, today); wants[wants.size - 1] = Want(x.id, x.number, x.customer, x.gross, 0, x.rates, live = false)
            val less = AdvanceInvoices.deductionLines(db, AdvanceInvoices.job(db, c, a.id)!!, job.size)
            // Tax is taken on what is left of each rate after the deductions.
            val rest = grossOf(listOf(Line(1, 300_000 - 100_033 - 50_000, TaxRateType.STANDARD), Line(1, 20_020 - 7_777, TaxRateType.REDUCED)), small, 0, false)
            store(c, job, small, 0, false, dates(none, first(none, false, if (small) 0 else 1, 4), if (small) 1 else 3), none, listOf(20_000),
                change = { it.copy(invoiceKind = InvoiceKind.FINAL, advanceGroupId = a.id, advanceLabel = "TEST Bad") }, more = less, moreCents = rest - grossOf(job, small, 0, false))
        }
        // Invoices from before Kontor: one amount, no lines.
        val old = customer(43)
        for ((paid, due) in listOf(0L to 5L, 12_345L to 5L, 45_678L to 5L, 0L to -5L)) {
            val number = "Alt T%04d".format(++nr); val d = today.minusDays(due)
            val id = db.invoiceDao().upsert(Invoice(invoiceNumber = number, customerId = old, templateId = template, invoiceDate = d.minusDays(14), performanceDate = d.minusDays(14), status = InvoiceStatus.FINALIZED, isImported = true, importedGrossTotal = 456.78))
            if (paid > 0) app.invoiceRepository.addPayment(id, paid / 100.0, minOf(d, today), "")
            wants += Want(id, number, old, 45_678, paid, listOf(Rate(d, 45_678)), imported = true)
        }
    }

    /** The ten-year business beside it: each invoice one payment, 14 days; worked out from its stored lines. */
    private suspend fun tenYears() = app.database.run {
        val lines = invoiceLineItemDao().getAll().groupBy { it.invoiceId }; val pays = paymentDao().observeAll().first().groupBy { it.invoiceId }; val mine = wants.map { it.id }.toSet()
        invoiceDao().getAll().filter { it.id !in mine && !it.isStornoInvoice }.map { i ->
            val g = lines[i.id].orEmpty().sumOf { it.quantity.toLong() * plain(it.unitPriceNet) }
            Want(i.id, i.invoiceNumber!!, i.customerId, g, pays[i.id].orEmpty().sumOf { plain(it.amount) }, listOf(Rate(i.invoiceDate.plusDays(14), g)))
        }
    }

    // ------------------------------------------------------------ pages

    private var page by mutableStateOf<Pair<Any, @Composable () -> Unit>?>(null)
    private val clicks get() = nodes(merged = true)
    private fun nodes(merged: Boolean): List<SemanticsNode> = rule.onAllNodes(isRoot(), useUnmergedTree = !merged).fetchSemanticsNodes().flatMap { r ->
        val out = mutableListOf<SemanticsNode>(); fun walk(n: SemanticsNode) { out += n; n.children.forEach(::walk) }; walk(r); out }
    private fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text }?.replace('\u00a0', ' ')?.replace('\u202f', ' ').orEmpty()
    private fun texts(merged: Boolean = false) = nodes(merged).map(::text).filter { it.isNotEmpty() }

    private fun open(name: Any, ready: (List<String>) -> Boolean, content: @Composable () -> Unit) {
        rule.runOnUiThread { page = name to content }
        val end = System.nanoTime() + 60_000_000_000
        while (true) { rule.waitForIdle(); ShadowLooper.idleMainLooper(); if (ready(texts())) break; assertTrue("$name is not ready: ${texts().take(30)}", System.nanoTime() < end); repeat(2000) { ShadowLooper.idleMainLooper(); java.util.concurrent.locks.LockSupport.parkNanos(20_000) } }
        repeat(3) { Thread.sleep(20); ShadowLooper.idleMainLooper(); rule.waitForIdle() }
    }
    private fun tap(label: (String) -> Boolean) { val a = clicks.first { label(text(it)) }.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!; rule.runOnUiThread { a() }; rule.waitForIdle() }

    /** What a drawn page says, line by line. */
    private class Sheet : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
        private val words = mutableListOf<Triple<Float, Float, String>>()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) { words += Triple(y, x, text) }
        fun lines() = words.groupBy { Math.round(it.first) }.toSortedMap().values.map { l -> l.sortedBy { it.second }.joinToString("  ") { it.third }.replace('\u00a0', ' ').replace('\u202f', ' ') }
    }

    @Before fun start() { WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build()) }

    @Test fun everyTotalMatchesItsParts() {
        val began = System.nanoTime()
        fun lap(s: String) = println("LAP $s ${(System.nanoTime() - began) / 1_000_000_000} s")
        val many = runBlocking {
            GuideSeed.base(app); template = app.database.invoiceTemplateDao().getDefault()!!.id
            TenYearData.fill(app, TenYearData.Scale(customers = 200, suppliers = 10, products = 30, openShare = 0.01, orders = 0, offers = 0, projects = 1, timeEntries = 0, receipts = 0, bankLines = 0, receivedInvoices = 0, purchaseOrders = 0, appointments = 0))
            lap("ten years"); fill(); lap("plans"); tenYears()
        }
        assertEquals(5000, many.size); assertEquals(5 * 5 * 7 + 5 + 3 + 8 + 4, wants.size)
        val all = many + wants; val live = all.filter { it.live }
        calculations(all, live); lap("calculations")
        rule.setContent { RechnungTheme { page?.let { (k, c) -> key(k) { Box(Modifier.requiredHeight(120_000.dp)) { c() } } } } }
        home(live); lap("start page"); openItems(live); lap("open items"); invoiceList(); lap("invoice list"); customers(live); lap("customers"); paymentCards(); lap("payment cards")
        runBlocking { export(all); lap("export"); handover(); lap("handover"); documents(); lap("documents"); letters(); lap("letters") }

        val red = kinds.filter { it.value.count > 0 }
        val report = "%d of %d kinds of amounts differ (%d invoices, %d of them with plans, %s)\n".format(red.size, kinds.size, all.size, wants.size, today) +
            red.entries.joinToString("\n") { (k, v) -> "- $k: ${v.count} of ${v.of}. Example ${v.example}" }
        println("REPORT $report\nAGREE " + kinds.filter { it.value.count == 0 }.entries.joinToString("; ") { "${it.key} (${it.value.of})" } + "\nEND")
        assertTrue(report, red.isEmpty())
    }

    /** The figures behind the pages on later days, over all invoices. */
    private fun calculations(all: List<Want>, live: List<Want>) = runBlocking {
        val db = app.database; val by = live.associateBy { it.id }
        val inv = db.invoiceDao().observeAll().first(); val items = db.invoiceLineItemDao().observeAll().first(); val pays = db.paymentDao().observeAll().first(); val letters = db.reminderDao().observeAll().first()
        for (plus in listOf(0L, 1, 7, 20, 35, 200)) {
            val day = today.plusDays(plus); val due = live.sumOf { it.overdue(day) }; val open = live.sumOf { it.open }
            val h = HomeSummary.compute(app, day)
            check("start page, total open, later days", day, plain(h.openAmount), open); check("start page, total overdue, later days", day, plain(h.overdueAmount), due)
            val o = OpenItems.compute(inv, items, pays, letters, emptyMap(), day)
            check("Offene Posten, total open, later days", day, plain(o.totalOpen), open); check("Offene Posten, total overdue, later days", day, plain(o.totalOverdue), due)
            assertEquals(live.filter { it.overdue(day) > 0 }.map { it.id }.toSet(), o.overdue.map { it.invoice.id }.toSet())
            for (r in InvoiceListView.rows(inv, items, pays, emptyMap(), true, day)) { val w = by[r.invoice.id] ?: continue
                check("invoice list, order and filter, later days", w, listOf(plain(r.gross), plain(r.due), r.overdue), listOf(w.gross, w.open, w.overdue(day) > 0)) }
        }
        val each = inv.associateBy { it.id }
        for (w in all) assertEquals("$w", w.gross, plain(TaxCalculator.totalsFor(each[w.id]!!, linesOf(items)[w.id].orEmpty()).grossTotal))
    }
    private var grouped: Map<Long, List<InvoiceLineItem>>? = null
    private fun linesOf(items: List<InvoiceLineItem>) = grouped ?: items.groupBy { it.invoiceId }.also { grouped = it }

    private fun home(live: List<Want>) {
        open("start page", { t -> t.any { it.startsWith("Überfällig: ") } }) { HomeScreen({}, {}, {}, {}, {}, {}, {}, {}, {}) }
        tap { it.startsWith("Alle ") && it.endsWith("anzeigen") }
        val late = live.filter { it.overdue(today) > 0 }; val t = texts()
        check("start page, „Überfällig“, total", today, euros(t.first { it.startsWith("Überfällig: ") }).single(), late.sumOf { it.overdue(today) })
        check("start page, „Überfällig“, number of invoices", today, Regex("Überfällig: (\\d+)").find(t.first { it.startsWith("Überfällig: ") })!!.groupValues[1].toInt(), late.size)
        check("start page, „Offen“, total", today, t.indexOf("Offen").let { euros(t[it + 1]).first() }, live.sumOf { it.open })
        val rows = texts(merged = true).filter { " · " in it && "fällig · " in it }.associateBy { it.substringBefore(" · ") }
        assertEquals(late.map { it.number }.toSet(), rows.keys)
        for (w in late) { val r = rows[w.number]!!
            check("start page, line of an overdue invoice", w, euros(r).first(), w.overdue(today))
            check("start page, line of an overdue invoice, since when", w, Regex("seit (\\S+) fällig").find(r)!!.groupValues[1], w.oldestOpen().format(de))
            if (w.letters.isNotEmpty()) check("start page, next letter", w, r.substringAfterLast(" · "), if (w.nextLetter == 1) "Zahlungserinnerung fällig" else "1. Mahnung fällig")
        }
    }

    private fun openItems(live: List<Want>) {
        open("Offene Posten", { t -> t.any { it.startsWith("Offen: ") } }) { OffenePostenScreen({}, {}) }
        val t = texts(); val late = live.filter { it.overdue(today) > 0 }; val owing = live.filter { it.open > 0 }
        check("Offene Posten, „Offen“, total", today, euros(t.first { it.startsWith("Offen: ") }).single(), owing.sumOf { it.open })
        check("Offene Posten, „Davon überfällig“, total", today, euros(t.first { it.startsWith("Davon überfällig: ") }).single(), late.sumOf { it.overdue(today) })
        val cards = texts(merged = true).filter { "Rechnung " in it && " vom " in it && "ällig " in it }.associateBy { Regex("Rechnung (.+?) vom ").find(it)!!.groupValues[1] }
        assertEquals(owing.map { it.number }.toSet(), cards.keys)
        for (w in owing) { val c = cards[w.number]!!
            check("Offene Posten, card, open", w, euros(c).contains(w.open), true)
            if (w.overdue(today) > 0) check("Offene Posten, card, names the overdue part", w, euros(c).filter { it == w.overdue(today) }.take(1), listOf(w.overdue(today)))
            check("Offene Posten, card, due date", w, Regex("ällig (?:seit|am) (\\d\\S+)").find(c)!!.groupValues[1], w.oldestOpen().format(de))
        }
    }

    /** „Überfällig: 10,00 € (offen 230,00 €)“, „Überfällig: 10,00 €“, „Offen: 10,00 €“, „Bezahlt“ → overdue and open. */
    private fun state(s: String): List<Long> = when { "Überfällig: " in s -> listOf(after(s, "Überfällig: ")!!, after(s, "(offen ") ?: after(s, "Überfällig: ")!!); "Offen: " in s -> listOf(0L, after(s, "Offen: ")!!); else -> listOf(0L, 0L) }

    private fun invoiceList() {
        open("invoice list", { t -> wants.all { w -> w.number in t } && t.count { it.startsWith("Überfällig: ") || it.startsWith("Offen: ") } >= wants.count { it.open > 0 } && "…" !in t }) { InvoicesScreen({}) }
        val rows = texts(merged = true).map { it.split(" | ") }; val byNumber = wants.associate { w -> w.number to rows.single { w.number in it }.joinToString(" | ") }
        for (w in wants) { val r = byNumber[w.number]!!
            check("invoice list, invoice total", w, euros(r).contains(w.gross), true); check("invoice list, overdue and open", w, state(r), listOf(w.overdue(today), w.open)) }
    }

    private fun customers(live: List<Want>) {
        val mine = wants.groupBy { it.customer }
        open("customers", { t -> t.any { it.startsWith("Überfällig: ") || it.startsWith("Offen: ") } && t.count { it.startsWith("TEST Raten ") } == mine.size }) { CustomersScreen({}, {}) }
        val top = texts().first { "offen gesamt" in it }
        check("customer list, „offen gesamt“", today, after(top, "offen gesamt"), live.sumOf { it.open }); check("customer list, overdue in all", today, euros(top).getOrNull(1), live.sumOf { it.overdue(today) })
        val rows = texts(merged = true).filter { "TEST Raten " in it }.associateBy { Regex("TEST Raten \\d+").find(it)!!.value }
        val names = runBlocking { app.database.customerDao().getAll().associate { it.id to it.name } }
        for ((c, l) in mine) check("customer list, overdue and open", names[c]!!, state(rows[names[c]]!!), listOf(l.sumOf { it.overdue(today) }, l.sumOf { it.open }))
        for ((c, l) in mine) {
            open("history of ${names[c]}", { t -> l.all { it.number in t } && "Übersicht" in t }) { CustomerHistoryScreen(c, {}, {}) }
            val t = texts(); fun line(label: String) = t.indexOfFirst { it.startsWith(label) }.let { euros(t[it + 1]).single() }
            val who = names[c]!!; val ok = l.filter { it.live }
            check("customer history, „Abgerechnet“", who, line("Abgerechnet"), ok.sumOf { it.gross }); check("customer history, „Bezahlt“", who, line("Bezahlt"), ok.sumOf { it.paid })
            check("customer history, „Offen“", who, line("Offen"), ok.sumOf { it.open }); check("customer history, „Davon überfällig“", who, line("Davon überfällig"), ok.sumOf { it.overdue(today) })
            // Too much paid on one invoice hides behind the sum: unless the page says so, the three figures do not add up.
            check("customer history, „Abgerechnet“ = „Bezahlt“ + „Offen“", who, line("Bezahlt") + line("Offen") - (after(t.firstOrNull { "berzahlt" in it }.orEmpty(), "berzahlt") ?: 0), line("Abgerechnet"))
            val cards = texts(merged = true).filter { "Antippen für alle Details" in it }.map { it to it.split(" | ") }
            for (w in l) { val r = cards.single { w.number in it.second }.first
                check("customer history, invoice, total", w, euros(r).first(), w.gross); check("customer history, invoice, overdue and open", w, state(r.substringBefore("Zahlungseingänge:")), listOf(w.overdue(today), w.open))
                if (w.open in 1 until w.gross) check("customer history, invoice, paid so far", w, after(r, "Bisher bezahlt: "), w.paid) }
        }
    }

    /** The payments card of the invoice page, all of them below each other. */
    private fun paymentCards() {
        val ok = wants.filter { it.live }
        val data = runBlocking { ok.map { w -> val i = app.database.invoiceDao().getById(w.id)!!; val p = app.database.paymentDao().getForInvoice(w.id); val t = TaxCalculator.totalsFor(i, app.database.invoiceLineItemDao().getForInvoice(w.id)); Triple(w, t, p) to PaymentEvaluator.evaluateInvoice(i, t.grossTotal, p.map { it.amount }) } }
        for ((n, part) in data.chunked(40).withIndex()) {
            open("payments $n", { t -> t.count { it.startsWith("Rechnungsbetrag: ") } == part.size }) { Column { part.forEach { (d, s) -> Box(Modifier.testTag(d.first.number)) { PaymentsCard(d.second, s, d.third, {}, { _, _ -> }) } } } }
            for (box in nodes(merged = false).filter { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("T0") == true || it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("Alt") == true }) {
                val w = ok.single { it.number == box.config[SemanticsProperties.TestTag] }
                val t = mutableListOf<String>(); fun walk(x: SemanticsNode) { text(x).takeIf { it.isNotEmpty() }?.let { t += it }; x.children.forEach(::walk) }; walk(box)
                val gross = after(t.first { it.startsWith("Rechnungsbetrag: ") }, ":")!!; val paid = after(t.first { it.startsWith("Bezahlt: ") }, ":")!!; val head = t.firstOrNull { it.startsWith("Offen: ") }
                val open = head?.let { after(it, "Offen: ") } ?: 0L; val late = head?.let { after(it, "davon überfällig ") } ?: 0L
                check("invoice page, head: total, paid, open, overdue", w, listOf(gross, paid, open, late), listOf(w.gross, w.paid, w.open, w.overdue(today)))
                check("invoice page, total = paid + open (paid too much is not named)", w, paid + open - (t.firstNotNullOfOrNull { after(it, "berzahlt") } ?: 0), gross)
                if (w.rates.size > 1) {
                    val lines = t.indices.filter { Regex("\\d+\\. Rate · .*").matches(t[it]) }.map { t[it] to t.getOrNull(it + 1).orEmpty() }
                    assertEquals("$w $t", w.rates.size, lines.size)
                    check("invoice page, instalments, due dates", w, lines.map { Regex("\\d\\d\\.\\d\\d\\.\\d{4}").find(it.first)!!.value }, w.rates.map { it.date.format(de) })
                    // What a line says is still open: the amount behind „noch“, nothing when paid, otherwise its amount.
                    val named = lines.map { (a, b) -> val s = "$a $b"; if ("bezahlt" in s) 0L else after(s, "noch ") ?: euros(s).first() }
                    check("invoice page, open amounts of the instalments = „Offen“", w, named.sum(), w.open)
                    check("invoice page, overdue instalments = „davon überfällig“", w, named.zip(lines).filter { "überfällig" in it.second.second }.sumOf { it.first }, w.overdue(today))
                }
            }
        }
    }

    // ------------------------------------------------------------ files and letters

    private suspend fun export(all: List<Want>) {
        val zip = File(app.cacheDir, "TEST-export.zip")
        TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(LocalDate.of(2010, 1, 1), today, "TEST"), TaxAdvisorExport.Options(includePdfs = false), zip) { null }
        fun csv(z: ZipFile, name: String) = z.getInputStream(z.getEntry(name)).readBytes().toString(Charsets.UTF_8).removePrefix("\uFEFF").trim().split("\r\n").map { l -> l.split(";").map { it.trim('"') } }
        fun c(s: String) = amount.matchEntire(s)?.let(::cents)
        ZipFile(zip).use { z ->
            val bills = csv(z, "Rechnungen.csv"); val head = bills[0]; val rows = bills.drop(1).associateBy { it[0] }
            fun col(starts: String) = head.indexOfFirst { it.startsWith(starts) }
            val sent = all.filter { !it.issued.isAfter(today) }
            assertEquals(sent.size + 5, rows.size)
            for (w in sent) { val r = rows[w.number]!!
                check("tax export, invoice: total, paid, open", w, listOf(c(r[col("Brutto")]), c(r[col("Bezahlt bis")]), c(r[col("Offen")])), listOf(w.gross, w.paid, w.open))
                check("tax export, invoice, paid too much", w, c(r[col("Überzahlt")]), if (w.live) w.overpaid else 0L)
                if (w.live) check("tax export, invoice: total = paid + open - paid too much", w, c(r[col("Bezahlt bis")])!! + c(r[col("Offen")])!! - c(r[col("Überzahlt")])!!, c(r[col("Brutto")])) }
            val pays = csv(z, "Zahlungen.csv").drop(1).groupBy { it[1] }.mapValues { (_, l) -> l.sumOf { c(it[4])!! } }
            for (w in all) check("tax export, payments of an invoice", w, pays[w.number] ?: 0L, w.paid)
            val sum = csv(z, "Zusammenfassung.csv").associate { it[0] to it.getOrNull(1).orEmpty() }
            check("tax export, summary, total", today, c(sum["Brutto gesamt"]!!), rows.values.sumOf { c(it[col("Brutto")])!! }); check("tax export, summary, payments", today, c(sum["Zahlungseingänge im Zeitraum"]!!), all.sumOf { it.paid })
        }
    }

    private suspend fun handover() {
        val said = HandoverCheck.check(app, TaxAdvisorExport.Period(today.minusDays(900), today, "TEST"), today).map { it.text.replace('\u00a0', ' ') }.filter { "ist überfällig" in it }
        for (w in wants.filter { it.live && !it.imported && it.overdue(today) > 0 }) check("check before the handover, overdue invoice", w, euros(said.single { "Rechnung ${w.number} " in it }).filter { it == w.overdue(today) }.take(1), listOf(w.overdue(today)))
    }

    private suspend fun documents() {
        for (w in wants.filter { !it.imported }) {
            val (raw, data) = InvoiceRenderDataLoader.load(app, w.id)!!; val t = InvoiceRenderDataLoader.pdfTemplate(app, raw)
            val sheet = (0 until InvoicePdfRenderer.pageCount(t, data)).flatMap { n -> Sheet().also { InvoicePdfRenderer.drawPage(it, t, data, n) }.lines() }
            check("PDF, total", w, w.gross in sheet.flatMap(::euros), true)
            if (w.rates.size > 1) {
                val plan = sheet.flatMap { Regex("(\\d+)\\. Rate: (.*?) fällig am (\\S+)|(\\d+)\\. (\\d\\d\\.\\d\\d\\.\\d{4}) +(\\S+ €)").findAll(it).map { m -> val g = m.groupValues; if (g[1].isNotEmpty()) Triple(g[1].toInt(), g[3], euros(g[2]).single()) else Triple(g[4].toInt(), g[5], euros(g[6]).single()) } }.sortedBy { it.first }
                check("PDF, instalments", w, plan.map { "${it.second} ${eur(it.third)}" }, w.rates.map { "${it.date.format(de)} ${eur(it.cents)}" })
            } else check("PDF, due date", w, sheet.any { w.rates[0].date.format(de) in it }, true)

            val xml = EInvoiceExport.renderXml(app, w.id)!!.xml; val sums = xml.substringAfter("<ram:SpecifiedTradeSettlementHeaderMonetarySummation>")
            fun x(tag: String) = Regex("<ram:$tag[^>]*>(-?[\\d.]+)<").find(sums)?.let { plain(BigDecimal(it.groupValues[1])) }
            check("e-invoice, amount to pay", w, x("DuePayableAmount"), w.gross); check("e-invoice, total less what was paid before", w, x("GrandTotalAmount")!! - (x("TotalPrepaidAmount") ?: 0), w.gross)
            val terms = Regex("<ram:SpecifiedTradePaymentTerms>.*?</ram:SpecifiedTradePaymentTerms>", RegexOption.DOT_MATCHES_ALL).findAll(xml).joinToString(" ") { it.value }
            fun named(r: Rate) = (r.date.format(de) in terms || r.date.format(DateTimeFormatter.BASIC_ISO_DATE) in terms) && (w.rates.size == 1 || eur(r.cents).removeSuffix(" €") in terms || BigDecimal(r.cents).movePointLeft(2).toPlainString() in terms)
            check(if (w.rates.size > 1) "e-invoice, instalments named with date and amount" else "e-invoice, due date", w, w.rates.count(::named), w.rates.size)
        }
    }

    private suspend fun letters() {
        for ((n, w) in wants.filter { it.live && it.overdue(today) > 0 }.withIndex()) {
            val fee = if (n % 3 == 0) 500L else 0L; val late = w.overdue(today); val rest = w.open - late
            val r = Reminders.create(app, w.id, today, 10, fee / 100.0)
            if (w.letters.isNotEmpty()) check("reminder letter, which one", w, r.title, if (w.nextLetter == 1) "Zahlungserinnerung" else "1. Mahnung")
            val (data, before) = ReminderPdfRenderer.load(app, r); val sheet = Sheet().also { ReminderPdfRenderer.draw(it, r, data, before) }.lines()
            check("reminder letter, amount asked for", w, euros(sheet.first { "aus Rechnung" in it }).last(), late); check("reminder letter, „Zu zahlen bis“", w, euros(sheet.first { it.startsWith("Zu zahlen bis") }).last(), late + fee)
            if (rest > 0) check("reminder letter, names what follows by plan", w, sheet.flatMap(::euros).filter { it == rest }.take(1), listOf(rest))
        }
    }
}
