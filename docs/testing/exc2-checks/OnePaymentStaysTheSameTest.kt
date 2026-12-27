package de.chc.rechnung.safety

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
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
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.AdvanceInvoices
import de.chc.rechnung.domain.HandoverCheck
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.ReminderPdfRenderer
import de.chc.rechnung.ui.screens.*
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Invoices with ONE payment look the same before and after a change of the instalments: 200 TEST invoices (terms, discounts,
 * tax, small business, partial, final, cancelled, imported, drafts, part payments, letters of all stages with and without a
 * fee). Each piece the app makes of them gets a checksum: the e-invoice byte by byte, invoice and letter as everything drawn
 * with place and pen, each line of the lists for the tax advisor, the next letters up to the refusal, the texts of the pages.
 *
 * The record is docs/testing/exc2-checks/one-payment/{files,pages}.txt. Every run writes what it finds to
 * app/build/one-payment/ (files.txt, pages.txt and the full text of every piece, to see what differs). The pages show the
 * real current day, so this runs with the day set from outside, see one-payment/run.sh.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
class OnePaymentStaysTheSameTest {
    @get:Rule val rule = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2027, 1, 15)
    private class Made(val i: Int, val id: Long, val number: String)
    private val made = mutableListOf<Made>()
    private val customers = mutableListOf<Long>()

    @Before fun start() {
        assertEquals("This check needs its own day, see one-payment/run.sh", day, LocalDate.now())
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    // ------------------------------------------------------------ 200 invoices

    private fun small(i: Int) = i / 10 % 3 == 0
    private fun lines(i: Int): List<InvoiceLineItem> {
        fun l(d: String, q: Double, u: String, p: Double, t: TaxRateType) = InvoiceLineItem(invoiceId = 0, position = 0, description = d, quantity = q, unit = u, unitPriceNet = p, taxRateType = t, grossPricing = i % 7 == 4)
        val s = TaxRateType.STANDARD; val r = TaxRateType.REDUCED
        return when (i % 9) {
            0 -> listOf(l("TEST Buche, ofenfertig, 33 cm", 3.0, "Ster", 110.0, r))
            1 -> listOf(l("TEST Buche", 2.0, "Ster", 105.5, r), l("TEST Lieferung", 1.0, "pauschal", 35.0, s))
            2 -> listOf(l("TEST Schüttgut & „Späne“ <fein>", 2.125, "m³", 0.3333, s), l("TEST Öl", 7.0, "l", 13.37, s))
            3 -> listOf(l("TEST Eine sehr lange Beschreibung, die auf der Rechnung sicher nicht in eine Zeile passt und deshalb umbricht, mit Maßen 120 × 80 cm und Farbe Grün", 11.0, "Stück", 75.63, s))
            4 -> listOf(l("TEST Arbeit", 7.75, "Std.", 58.82, s), l("TEST Steuerfrei", 1.0, "Stück", 100.0, TaxRateType.ZERO))
            5 -> (1..34).map { l("TEST Position $it", it.toDouble(), "Stück", 1.0 + it / 100.0, if (it % 2 == 0) s else r) }
            6 -> listOf(l("TEST Groß", 1234.5, "kg", 98.76, s))
            7 -> listOf(l("TEST Bau", 1.0, "pauschal", 4321.0, if (small(i)) s else TaxRateType.REVERSE_CHARGE))
            else -> listOf(l("TEST Ware", 4.0, "Stück", 19.99, r), l("TEST Gutschrift", 1.0, "Stück", -5.0, r))
        }.mapIndexed { n, x -> x.copy(position = n) }
    }

    private suspend fun fill() {
        val db = app.database; val repo = app.invoiceRepository
        GuideSeed.base(app)
        val company = app.settingsRepository.settingsFlow.first().copy(eInvoice = true)
        for (n in 1..12) customers += GuideSeed.addCustomer(app, Customer(customerNumber = "${31000 + n}", name = "TEST Eine Zahlung %02d".format(n), street = if (n == 5) "Dorfplatz" else "Prüfweg", houseNumber = if (n == 5) "" else "$n", noHouseNumber = n == 5,
            postalCode = "67471", city = "Elmstein", email = if (n % 2 == 0) "test$n@example.com" else "", vatId = if (n % 3 == 0) "DE123456789" else "", buyerReference = if (n % 4 == 0) "04011000-12345-67" else "",
            country = if (n == 7) "Österreich" else "Deutschland", taxRelevant = n != 11))
        val templates = db.invoiceTemplateDao().observeAll().first().sortedBy { it.id }
        var job: Long? = null
        var asSmall: Boolean? = null
        for (i in 0 until 200) {
            val date = day.minusDays(if (i < 100) 100 + (99 - i) * 3L else 199L - i); val special = i % 25 // in each 25: 10, 11 partial, 12 final, 15 imported, 18 and 21 cancelled, 23 draft
            if (asSmall != small(i)) { asSmall = small(i); app.settingsRepository.save(company.copy(isKleinunternehmer = small(i))) }
            val customer = customers[if (special in 10..12) i / 25 else (i * 5 + i / 12) % 12]
            val terms = when (i % 8) { 3 -> PaymentTerms.IMMEDIATE; 5 -> PaymentTerms.ON_RECEIPT; 7 -> PaymentTerms.CASH_ON_DELIVERY; else -> PaymentTerms.DAYS }
            val days = listOf(14, 7, 30, 0, 45)[i % 5]
            val due = date.plusDays(days.toLong()).takeIf { i % 3 != 1 }
            if (special == 15) {
                val number = "Alt T%03d".format(i)
                val id = db.invoiceDao().upsert(Invoice(invoiceNumber = number, customerId = customer, templateId = templates[0].id, invoiceDate = date, performanceDate = date, status = InvoiceStatus.FINALIZED, isImported = true, importedGrossTotal = 456.78,
                    paymentTermsDays = days, firstDueDate = due))
                made += Made(i, id, number); pay(i, id, date); continue
            }
            var invoice = Invoice(customerId = customer, templateId = templates[i % templates.size].id, invoiceDate = date, performanceDate = if (i % 4 == 0) null else date.minusDays(3), performanceEndDate = if (i % 12 == 1) date.minusDays(1) else null,
                paymentTermsDays = days, paymentTerms = terms, firstDueDate = due, discountPercent = listOf(0, 0, 5, 10, 0, 15, 50)[i % 7], taxRelevant = i % 11 != 3, paymentType = PaymentType.values()[i / 2 % 3],
                notes = if (i % 6 == 2) "TEST Hinweis\nzweite Zeile" else "", introText = if (i % 9 == 4) "TEST Einleitung für {Monat}, Rechnung vom {Rechnungsdatum}" else null, installmentCount = 1, installmentInterval = InstallmentInterval.values()[i % 3],
                deliveryAddressEnabled = i % 10 == 6, deliveryName = "TEST Lager", deliveryStreet = "Hofgasse", deliveryHouseNumber = "3", deliveryPostalCode = "24937", deliveryCity = "Flensburg")
            var items = lines(i)
            if (special in 10..12) {
                val partial = special < 12
                invoice = invoice.copy(invoiceKind = if (partial) InvoiceKind.PARTIAL else InvoiceKind.FINAL, advanceLabel = "TEST Bad", advanceGroupId = if (special == 10) null else job, introText = null, discountPercent = 0, taxRelevant = true)
                items = listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Bad", quantity = 1.0, unit = "pauschal", unitPriceNet = if (partial) 500.0 + i else 3000.0 + i, taxRateType = TaxRateType.STANDARD))
                if (!partial) items = items + AdvanceInvoices.deductionLines(db, AdvanceInvoices.job(db, customer, job!!)!!, 1)
            }
            val id = repo.saveDraft(invoice, items)
            if (special == 23) { made += Made(i, id, "Entwurf %03d".format(i)); continue }
            val number = repo.finalize(id, date).invoiceNumber!!
            if (special == 10) job = id
            made += Made(i, id, number)
            if (i % 2 == 0) pay(i, id, date)
            letters(i, id, due ?: date.plusDays(days.toLong()))
            if (i % 2 == 1) pay(i, id, date)
            if (special == 18 || special == 21) { val storno = repo.cancelWithStornoInvoice(id, date.plusDays(1)); made += Made(1000 + i, storno, db.invoiceDao().getById(storno)!!.invoiceNumber!!) }
        }
    }

    /** Nothing, a part, all in one, all in two, too much, a part paid and taken back; never after the fixed day. */
    private suspend fun pay(i: Int, id: Long, date: LocalDate) {
        val gross = de.chc.rechnung.domain.TaxCalculator.totalsFor(app.database.invoiceDao().getById(id)!!, app.database.invoiceLineItemDao().getForInvoice(id)).grossTotal
        if (gross.signum() <= 0 || app.database.paymentDao().getForInvoice(id).isNotEmpty()) return
        fun part(percent: Int) = gross.multiply(java.math.BigDecimal(percent)).movePointLeft(2).setScale(2, java.math.RoundingMode.DOWN)
        val sums = when (i / 2 % 6) { 0 -> emptyList(); 1 -> listOf(part(30)); 2 -> listOf(gross); 3 -> listOf(part(40), gross - part(40)); 4 -> listOf(gross + java.math.BigDecimal("12.50")); else -> listOf(part(50)) }
        sums.forEachIndexed { n, s -> app.invoiceRepository.addPayment(id, s.toDouble(), minOf(day, date.plusDays(4L + 9 * n)), if (n == 1) "TEST Rest" else "") }
        if (i / 2 % 6 == 5) app.invoiceRepository.reversePayment(app.database.paymentDao().getForInvoice(id).last(), "TEST doppelt", minOf(day, date.plusDays(9)))
    }

    /** None to all three stages, written by the app itself on days gone by; every third with a fee. */
    private suspend fun letters(i: Int, id: Long, due: LocalDate) {
        for (n in 1..(i / 3 % 4)) { val on = due.plusDays(15L * n - 10); if (on.isAfter(day)) return
            runCatching { Reminders.create(app, id, on, if (i % 2 == 0) 10 else 7, if (i % 3 == 0) 2.5 * n else 0.0) }.onFailure { return } }
    }

    // ------------------------------------------------------------ the record

    private val pieces = sortedMapOf<String, String>()
    private fun piece(name: String, text: String) { assertEquals("„$name“ twice", null, pieces.put(name, text)) }
    private fun sum(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(6).joinToString("") { "%02x".format(it) }

    /** One line per invoice or page: its pieces with their checksums; below the full text of the [shown] ones. */
    private fun record(all: Map<String, String>, shown: List<String>) = buildString {
        all.entries.groupBy { it.key.substringBefore('/') }.forEach { (of, l) -> append(of); l.forEach { append(" ${it.key.substringAfter('/')}:${sum(it.value)}") }; append('\n') }
        shown.forEach { append("\n=== $it\n${all.getValue(it).trimEnd()}\n") }
    }
    private fun sums(record: String) = record.substringBefore("\n\n===").lines().filter { it.isNotBlank() }.flatMap { l ->
        val name = l.split(" ").let { p -> p.takeWhile { ':' !in it }.joinToString(" ") }; l.removePrefix(name).trim().split(" ").map { "$name/${it.substringBefore(':')}" to it.substringAfter(':') } }.toMap()
    private fun differ(before: String, now: String): List<String> { val a = sums(before); val b = sums(now); return (a.keys + b.keys).filter { a[it] != b[it] }.sorted() }

    /** The new lines „Überzahlt: …“ of a page, taken out of it. */
    private val tooMuch = sortedMapOf<String, List<String>>()
    private fun page(name: String, texts: List<String>) { texts.filter { it.startsWith("Überzahlt: ") }.takeIf { it.isNotEmpty() }?.let { tooMuch[name] = it.map { t -> t.removePrefix("Überzahlt: ").replace('\u00a0', ' ') } }; piece(name, texts.filterNot { it.startsWith("Überzahlt: ") }.joinToString("\n")) }

    private fun compare(kind: String, shown: List<String>) {
        val out = File("build/one-payment").apply { mkdirs() }; val now = record(pieces, shown)
        File(out, "$kind.txt").writeText(now); File(out, "$kind-full.txt").writeText(pieces.entries.joinToString("\n") { "=== ${it.key}\n${it.value}" })
        println("ZZ $kind: ${made.size} invoices, ${pieces.size} pieces; by kind " + pieces.keys.groupingBy { it.substringAfter('/').trimEnd { c -> c.isDigit() } }.eachCount())
        // One character more, less or other in any one piece is noticed, and only that piece is named.
        for (k in pieces.keys) { val t = pieces.getValue(k); assertTrue("$k is empty", t.isNotEmpty()); val at = sum(k).toLong(16).mod(t.length)
            for (other in listOf(t.replaceRange(at, at + 1, if (t[at] == 'x') "y" else "x"), t.removeRange(at, at + 1), t + " ")) assertTrue(k, sum(other) != sum(t)) }
        for (k in pieces.keys.shuffled(java.util.Random(1)).take(25)) assertEquals(listOf(k), differ(now, record(pieces + (k to pieces.getValue(k) + "."), shown)))
        val before = File("../docs/testing/exc2-checks/one-payment/$kind.txt"); assertTrue("There is no record yet: copy app/build/one-payment/$kind.txt", before.exists())
        val d = differ(before.readText(), now)
        assertTrue("${d.size} of ${pieces.size} pieces are not as before (full text now: app/build/one-payment/$kind-full.txt):\n" + d.take(60).joinToString("\n"), d.isEmpty())
        assertEquals("the texts shown", before.readText().trim(), now.trim())
    }

    /** Everything drawn on one page: what, where, with which pen. */
    private class Sheet : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
        val out = StringBuilder()
        private fun pen(p: Paint?) = p?.run { "[$textSize ${Integer.toHexString(color)} ${typeface?.style ?: 0} $strokeWidth $style $textAlign]" }
        private fun add(s: String) { out.append(s).append('\n') }
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) = add("text $x $y ${pen(paint)} $text")
        override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) = add("text $x $y ${pen(paint)} ${text.substring(start, end)}")
        override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) = add("text $x $y ${pen(paint)} ${text.substring(start, end)}")
        override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) = add("text $x $y ${pen(paint)} ${String(text, index, count)}")
        override fun drawLine(a: Float, b: Float, c: Float, d: Float, paint: Paint) = add("line $a $b $c $d ${pen(paint)}")
        override fun drawRect(a: Float, b: Float, c: Float, d: Float, paint: Paint) = add("rect $a $b $c $d ${pen(paint)}")
        override fun drawRect(r: RectF, paint: Paint) = add("rect $r ${pen(paint)}")
        override fun drawRect(r: Rect, paint: Paint) = add("rect $r ${pen(paint)}")
        override fun drawBitmap(b: Bitmap, x: Float, y: Float, paint: Paint?) = add("picture $x $y")
        override fun drawBitmap(b: Bitmap, s: Rect?, d: RectF, paint: Paint?) = add("picture $d")
        override fun drawBitmap(b: Bitmap, s: Rect?, d: Rect, paint: Paint?) = add("picture $d")
        override fun rotate(degrees: Float) { add("turn $degrees"); super.rotate(degrees) }
        override fun translate(dx: Float, dy: Float) { add("move $dx $dy"); super.translate(dx, dy) }
        override fun scale(sx: Float, sy: Float) { add("scale $sx $sy"); super.scale(sx, sy) }
        override fun save(): Int { add("save"); return super.save() }
        override fun restore() { add("restore"); super.restore() }
    }

    // ------------------------------------------------------------ files and letters

    /** Real letter widths, so that places and line breaks are those of a phone. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) fun filesAndLetters() = runBlocking {
        fill(); val db = app.database; var lettersSent = 0
        for (m in made) {
            EInvoiceExport.renderXml(app, m.id)?.let { piece("${m.number}/xml", it.fileBaseName + "\n" + it.profile + "\n" + it.xml) }
            val (raw, data) = InvoiceRenderDataLoader.load(app, m.id)!!
            for ((name, t) in listOf("pdf" to InvoiceRenderDataLoader.pdfTemplate(app, raw), "print" to raw)) if (name == "pdf" || t.mode == TemplateMode.OVERLAY_ON_BLANK)
                piece("${m.number}/$name", (0 until InvoicePdfRenderer.pageCount(t, data)).joinToString("") { n -> "page ${n + 1}\n" + Sheet().also { InvoicePdfRenderer.drawPage(it, t, data, n) }.out })
            for (r in db.reminderDao().getForInvoice(m.id).sortedBy { it.id }) { piece("${m.number}/letter${r.level}", letter(r)); lettersSent++ }
        }
        // The lists for the tax advisor, line by line; the summary without the minute it was made.
        val all = TaxAdvisorExport.loadAll(app); val period = TaxAdvisorExport.Period(LocalDate.of(2025, 1, 1), day, "TEST"); val chosen = TaxAdvisorExport.select(all, period, TaxAdvisorExport.Options()).first
        val bills = TaxAdvisorExport.invoicesCsv(chosen, day).trim().split("\r\n").map { it.split(";") }
        // 772 adds one column at the end, „Überzahlt“: worked out here from the columns before it; the rest must be as before.
        val more = bills[0].last() == "Überzahlt"
        fun cents(t: String) = t.replace(".", "").replace(",", "").toLong()
        val gross = bills[0].indexOf("Brutto"); val paid = bills[0].indexOfFirst { it.startsWith("Bezahlt bis") }
        if (more) println("ZZ paid too much: " + bills.drop(1).count { b -> val o = if (b[3] == "Storniert" || b[3].startsWith("Stornorechnung")) 0L else (cents(b[paid]) - cents(b[gross])).coerceAtLeast(0); assertEquals(b[0], o, cents(b.last())); o > 0 } + " of ${bills.size - 1}")
        for ((n, b) in bills.withIndex()) piece(if (n == 0) "Rechnungen.csv/head" else "${b[0]}/csv", (if (more) b.dropLast(1) else b).joinToString(";"))
        piece("Zahlungen.csv/all", TaxAdvisorExport.paymentsCsv(all, period)); piece("Positionen.csv/all", TaxAdvisorExport.linesCsv(chosen) { it.description })
        piece("Zusammenfassung.csv/all", TaxAdvisorExport.summaryCsv(chosen, all, period, app.settingsRepository.settingsFlow.first(), 0).lines().filterNot { it.startsWith("Erstellt am") }.joinToString("\n"))
        piece("Uebergabe/all", HandoverCheck.check(app, period, day).joinToString("\n") { it.text })
        // Letters still to come: one after the other until the app says no; the stage, what it says, and the letter itself.
        for (m in made) {
            val said = StringBuilder(); var n = 0
            while (true) { val r = runCatching { Reminders.create(app, m.id, day, 10, if (n == 1) 5.0 else 0.0) }
                said.append(r.fold({ "${it.level} ${it.title} ${it.date} ${it.deadline} ${it.fee} ${it.openAmount}\n${letter(it)}" }, { "${it.javaClass.simpleName}: ${it.message}\n" })); n++; if (r.isFailure) break; assertTrue(n < 5) }
            piece("${m.number}/next", said.toString())
        }
        println("ZZ letters before: $lettersSent, refusals: " + pieces.filterKeys { it.endsWith("/next") }.values.groupingBy { it.trim().lines().last() }.eachCount() + ", letters left " + pieces.filterKeys { it.endsWith("/next") }.values.groupingBy { it.lines().count { l -> "text" in l && "Zu zahlen bis" in l } }.eachCount())
        val oneLetter = pieces.keys.first { it.endsWith("letter2") }
        compare("files", listOf("Rechnungen.csv/head", oneLetter.replace("letter2", "xml"), oneLetter, oneLetter.replace("letter2", "next"), "Uebergabe/all"))
    }

    private suspend fun letter(r: Reminder): String { val (data, before) = ReminderPdfRenderer.load(app, r); return Sheet().also { ReminderPdfRenderer.draw(it, r, data, before) }.out.toString() }

    // ------------------------------------------------------------ pages

    private var page by mutableStateOf<Pair<Any, @Composable () -> Unit>?>(null)
    private fun nodes(): List<SemanticsNode> = rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().flatMap { r -> val out = mutableListOf<SemanticsNode>(); fun walk(n: SemanticsNode) { out += n; n.children.forEach(::walk) }; walk(r); out }
    /** Every text, text in fields, and the words read aloud for pictures. */
    private fun texts() = nodes().flatMap { n -> listOfNotNull(n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text }, n.config.getOrNull(SemanticsProperties.EditableText)?.text?.let { "[$it]" }, n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString { "($it)" }) }

    /** Opens a page and reads it once [ready] and unchanged for 15 looks in a row. */
    private fun open(name: String, ready: (List<String>) -> Boolean, content: @Composable () -> Unit): List<String> { rule.runOnUiThread { page = name to content }; return settled(name, ready) }
    private fun settled(name: String, ready: (List<String>) -> Boolean): List<String> {
        val end = System.nanoTime() + 60_000_000_000; var last = listOf<String>(); var same = 0
        while (same < 15) { repeat(200) { ShadowLooper.idleMainLooper(); java.util.concurrent.locks.LockSupport.parkNanos(20_000) }; rule.waitForIdle(); val t = texts(); if (t == last && ready(t)) same++ else same = 0; last = t
            assertTrue("$name is not ready: ${t.size} ${t.take(20)} … ${t.takeLast(20)}; not there: ${made.map { it.number }.filter { it !in t }.take(20)}", System.nanoTime() < end) }
        return last
    }

    @Test fun pages() {
        runBlocking { fill() }
        rule.setContent { RechnungTheme { page?.let { (k, c) -> key(k) { Box(Modifier.requiredHeight(90_000.dp)) { c() } } } } }
        val issued = made.filter { !it.number.startsWith("Entwurf") }; val names = runBlocking { app.database.customerDao().getAll().associate { it.id to it.name } }
        open("start", { t -> t.any { it.startsWith("Überfällig: ") } }) { HomeScreen({}, {}, {}, {}, {}, {}, {}, {}, {}) }.also { page("Seiten/start", it) }
        nodes().first { n -> n.config.getOrNull(SemanticsActions.OnClick) != null && n.children.any { c -> c.config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith("Alle ") && it.text.endsWith("anzeigen") } == true } }.config[SemanticsActions.OnClick].action!!.let { a -> rule.runOnUiThread { a() } }
        page("Seiten/startAlle", settled("start, all", { t -> t.count { " · " in it } > 5 }))
        page("Seiten/offene", open("open items", { t -> t.any { it.startsWith("Offen: ") } }) { OffenePostenScreen({}, {}) })
        page("Seiten/rechnungen", open("invoices", { t -> issued.all { m -> t.any { it.startsWith(m.number) } } && "…" !in t }) { InvoicesScreen({}) })
        page("Seiten/kunden", open("customers", { t -> t.any { "offen gesamt" in it } && t.count { it.startsWith("TEST Eine Zahlung") } == 12 }) { CustomersScreen({}, {}) })
        for ((n, c) in customers.withIndex()) page("Seiten/historie${n + 1}", open("history ${names[c]}", { t -> "Übersicht" in t }) { CustomerHistoryScreen(c, {}, {}) })
        val letters = runBlocking { made.associate { m -> m.id to if (app.database.invoiceDao().getById(m.id)!!.status == InvoiceStatus.FINALIZED) app.database.reminderDao().getForInvoice(m.id).size else 0 } }
        // The picture of the page and the letters arrive after the rest.
        for (m in made) page("${m.number}/seite", open("preview ${m.number}", { t -> t.any { it.startsWith("(Rechnung als Seite") || it.startsWith("(Rechnung, Seite ") || m.number.startsWith("Alt") && it.startsWith("Bezahlt: ") } &&
            t.count { it.endsWith(" teilen oder drucken)") } == letters[m.id] }) { if (m.number.startsWith("Alt")) ImportedInvoiceScreen(m.id, {}) else InvoicePreviewScreen(m.id, {}) })
        // Named on the page of exactly the invoices with more money than their total, and in their customers' histories: there once per invoice and once for all.
        runBlocking {
            fun eur(c: Long) = "%,d,%02d €".format(java.util.Locale.GERMANY, c / 100, c % 100)
            val must = sortedMapOf<String, List<String>>(); val by = sortedMapOf<Int, MutableList<Long>>()
            for (m in made) { val i = app.database.invoiceDao().getById(m.id)!!; val gross = de.chc.rechnung.domain.TaxCalculator.totalsFor(i, app.database.invoiceLineItemDao().getForInvoice(m.id)).grossTotal.movePointRight(2).longValueExact()
                val paid = app.database.paymentDao().getForInvoice(m.id).sumOf { Math.round(it.amount * 100) }; val o = paid - gross; if (i.isStornoInvoice || o <= 0) continue
                must["${m.number}/seite"] = listOf(eur(o)); if (i.status == InvoiceStatus.FINALIZED) by.getOrPut(customers.indexOf(i.customerId) + 1) { mutableListOf() } += o }
            for ((c, l) in by) must["Seiten/historie$c"] = listOf(eur(l.sum())) + l.map(::eur).reversed()
            if (tooMuch.isNotEmpty()) assertEquals(must.entries.joinToString("\n"), tooMuch.entries.joinToString("\n")); println("ZZ pages naming what was paid too much: ${tooMuch.size}")
        }
        val shown = pieces.keys.filter { it.endsWith("/seite") }.first { "2. Mahnung vom" in pieces.getValue(it) }
        compare("pages", listOf("Seiten/start", shown))
    }
}
