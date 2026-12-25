package de.chc.rechnung.load

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.CustomerHistoryScreen
import de.chc.rechnung.ui.screens.CustomersScreen
import de.chc.rechnung.ui.screens.HomeScreen
import de.chc.rechnung.ui.screens.InvoicesScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import androidx.room.withTransaction
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Runs only with LOAD=1. Ten years of TEST data ([TenYearData]); times are from a server with Robolectric, not from a phone. */
abstract class Large {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val db get() = app.database
    /** So many of the 5,000 invoices belong to one customer, as with a wholesaler; made in [more]. */
    protected open val forOne = 0
    protected open suspend fun more() {}
    @Before fun fill() {
        assumeTrue(System.getenv("LOAD") == "1")
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        runBlocking(Dispatchers.IO) { db.clearAllTables(); GuideSeed.base(app); TenYearData.fill(app, TenYearData.Scale(invoices = 5000 - forOne)); more() }
        println("LARGE data: ${count("invoices")} invoices, ${count("customers")} contacts, ${count("expenses")} receipts, ${count("payments")} payments, ${count("bank_lines")} bank lines, database ${app.getDatabasePath("rechnungen.db").length() / MB} MB")
    }
    protected fun one(q: String) = runBlocking(Dispatchers.IO) { db.openHelper.readableDatabase.query(q).use { it.moveToFirst(); it.getString(0) } }
    protected fun count(t: String) = one("SELECT COUNT(*) FROM $t")
    private fun used() = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
    /** Time, and the most memory in use above the start (garbage included, so an upper value). */
    protected fun <T> timed(what: String, block: () -> T): T {
        repeat(2) { System.gc() }
        val from = used(); var top = from; var on = true
        val watch = Thread { while (on) { top = maxOf(top, used()); Thread.sleep(5) } }.apply { start() }
        val t = System.nanoTime()
        try { return block() } finally { val ms = (System.nanoTime() - t) / 1_000_000; on = false; watch.join(); println("LARGE $what: $ms ms, up to ${(top - from) / MB} MB more") }
    }
    protected companion object { const val MB = 1024L * 1024 }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class LargePagesTest : Large() {
    @get:Rule val compose = createMainThreadComposeRule()
    private var page by mutableStateOf<(@Composable () -> Unit)?>(null)
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /**
     * waitUntil sleeps 10 ms after each step on the main thread. A page that asks the database once per invoice would seem to need a minute that way (5,000 x 10 ms).
     * So the main thread runs without a break here and the page is looked at every 20 ms.
     */
    private fun await(done: () -> Boolean) {
        val until = System.nanoTime() + 60_000_000_000
        while (true) {
            val look = System.nanoTime() + 20_000_000
            while (System.nanoTime() < look) org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (done()) return
            check(System.nanoTime() < until) { "not there after 60 s" }
        }
    }
    override val forOne = 1600
    override suspend fun more() = db.withTransaction {
        val customer = db.customerDao().getAll().first { it.name.startsWith("TEST ") }.id
        for (i in 0 until forOne) {
            val date = LocalDate.of(2017, 1, 2).plusDays(i * 3650L / forOne)
            val draft = Invoice(customerId = customer, templateId = db.invoiceTemplateDao().getDefault()!!.id, invoiceDate = date, performanceDate = date, invoiceNumber = null, status = InvoiceStatus.DRAFT)
            val id = db.invoiceDao().upsert(draft)
            db.invoiceLineItemDao().upsertAll((1..3).map { InvoiceLineItem(invoiceId = id, position = it, description = "TEST Brennholz", quantity = 2.0, unit = "SRM", unitPriceNet = 80.0, taxRateType = TaxRateType.STANDARD) })
            db.invoiceDao().upsert(draft.copy(id = id, invoiceNumber = "G-${date.year}-${i + 1}", invoiceYear = date.year, invoiceSeq = 100_000 + i, status = InvoiceStatus.FINALIZED))
            db.paymentDao().upsert(Payment(invoiceId = id, amount = 480.0, date = date.plusDays(10)))
        }
    }

    @Test fun pages() {
        compose.setContent { RechnungTheme { page?.invoke() } }
        val busy = one("SELECT customerId FROM invoices GROUP BY customerId ORDER BY COUNT(*) DESC LIMIT 1").toLong()
        println("LARGE the customer page is the one of a customer with ${one("SELECT COUNT(*) FROM invoices WHERE customerId = $busy")} invoices")
        val newest = one("SELECT invoiceNumber FROM invoices ORDER BY invoiceDate DESC, id DESC LIMIT 1")
        val newestOf = one("SELECT invoiceNumber FROM invoices WHERE customerId = $busy ORDER BY invoiceDate DESC, id DESC LIMIT 1")
        val anyOpen = one("SELECT invoiceNumber FROM invoices i WHERE NOT EXISTS (SELECT 1 FROM payments p WHERE p.invoiceId = i.id) ORDER BY id LIMIT 1")
        repeat(2) { timed("start page, calculation alone") { runBlocking(Dispatchers.IO) { de.chc.rechnung.domain.HomeSummary.compute(app) } } }
        val pages = listOf<Triple<String, String, @Composable () -> Unit>>(
            Triple("start page", "To Do") { HomeScreen(onNewInvoice = {}, onNewCustomer = {}, onNewOffer = {}, onNewOrder = {}, onOpenInvoice = {}, onOpenDraft = {}, onOpenOrder = {}, onOpenOffer = {}, onOpenBackup = {}) },
            Triple("invoice list", newest) { InvoicesScreen(onOpenInvoice = {}) },
            Triple("open items", anyOpen) { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) },
            Triple("customer list", "TEST ") { CustomersScreen(onOpenCustomer = {}, onOpenHistory = {}) },
            Triple("customer page", newestOf) { CustomerHistoryScreen(customerId = busy, onBack = {}, onOpenInvoice = {}) },
        )
        for (round in 1..2) for ((name, sign, content) in pages) {
            timed("page, round $round, $name") {
                compose.runOnUiThread { page = content }
                try { await { there(sign) } } catch (e: Throwable) { println("LARGE $name: „$sign“ not seen in 60 s") }
            }
            compose.runOnUiThread { page = null }; compose.waitForIdle()
        }
        // The invoice list has no search field, the customer list has one.
        compose.runOnUiThread { page = pages[3].third }; await { there("TEST ") }
        val last = one("SELECT name FROM customers WHERE name LIKE 'TEST %' ORDER BY name DESC LIMIT 1")
        timed("search one of the customers") { compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(last); await { compose.onAllNodes(hasText(last, substring = true)).fetchSemanticsNodes().size > 1 && !there("TEST Annemarie") } }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LargeBackupTest : Large() {
    private val tables = listOf("invoices", "invoice_line_items", "payments", "customers", "products", "expenses", "expense_lines", "bank_lines", "orders", "offers", "time_entries", "appointments", "received_invoices", "purchase_orders")
    private fun state() = tables.associateWith { count(it) } + mapOf("paid" to one("SELECT CAST(ROUND(SUM(amount) * 100) AS INTEGER) FROM payments"), "receipts" to one("SELECT CAST(ROUND(SUM(gross) * 100) AS INTEGER) FROM expenses"), "billed" to one("SELECT CAST(ROUND(SUM(quantity * unitPriceNet) * 100) AS INTEGER) FROM invoice_line_items"),
        "check" to one("PRAGMA integrity_check"), "links" to one("SELECT COUNT(*) FROM pragma_foreign_key_check"))

    @Test fun exportBackupRestore() {
        val before = state(); println("LARGE before: $before")
        val zip = File(app.cacheDir, "large.zip")
        for (y in listOf(2026, 2025)) timed("export for the tax adviser, year $y, without PDFs") {
            runBlocking { TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), "$y"), TaxAdvisorExport.Options(), zip) { null } } }
        println("LARGE export ZIP ${zip.length() / 1024} KB")
        for (password in listOf(null, "TEST-geheim-123")) {
            BackupConfig(app).password = password
            val how = if (password == null) "without password" else "with password"
            BackupService.localDir(app).deleteRecursively()
            timed("backup, $how") { val r = runBlocking { BackupService.run(app, force = true, manual = true) }; if (r is BackupService.RunResult.Failed) println("LARGE backup says: ${r.message}") }
            val file = BackupService.listLocalBackups(app).first(); println("LARGE backup file ${file.length() / 1024} KB")
            runBlocking(Dispatchers.IO) { db.openHelper.writableDatabase.execSQL("DELETE FROM time_entries"); db.openHelper.writableDatabase.execSQL("DELETE FROM appointments") }
            assertEquals("really emptied", "0 0", count("time_entries") + " " + count("appointments"))
            timed("restore, $how") { runBlocking { when (val read = BackupService.inspect(app, file, password)) {
                is BackupService.Inspection.Ok -> read.contents.use { BackupService.restore(app, it) }
                else -> error("not readable: $read") } } }
            assertEquals("everything back, $how", before, state()); println("LARGE restored $how: all counts and sums as before")
        }
        BackupConfig(app).password = null
    }
}

/** Files with many rows on top of the large data: a bank statement and lists from another program, each read twice. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LargeFilesTest : Large() {
    private fun sum(t: String, c: String) = one("SELECT CAST(ROUND(SUM($c) * 100) AS INTEGER) FROM $t")
    @Test fun manyRows() {
        val rows = 3000
        fun cents(i: Int) = 1000 + i * 7
        val camt = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>" + (1..rows).joinToString("") { i ->
            "<Ntry><Amt Ccy=\"EUR\">${cents(i) / 100}.${"%02d".format(cents(i) % 100)}</Amt><CdtDbtInd>CRDT</CdtDbtInd><Sts><Cd>BOOK</Cd></Sts><BookgDt><Dt>${LocalDate.of(2027, 1, 1).plusDays(i / 20L)}</Dt></BookgDt><AcctSvcrRef>L$i</AcctSvcrRef><NtryDtls><TxDtls><RltdPties><Dbtr><Nm>TEST Zahler ${i % 90}</Nm></Dbtr></RltdPties><RmtInf><Ustrd>TEST Zahlung $i</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>" } + "</Stmt></BkToCstmrStmt></Document>"
        val csv = "Buchungstag;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag;Info\n" + (1..rows).joinToString("") { i -> "%02d.%02d.28;TEST Zahlung $i;TEST Zahler ${i % 90};;${cents(i) / 100},${"%02d".format(cents(i) % 100)};Umsatz gebucht\n".format(1 + i % 28, 1 + i % 12) }
        fun lines() = count("bank_lines").toInt()
        val bank = de.chc.rechnung.belege.bank.BankImport; val before = lines(); val money = sum("bank_lines", "amount").toLong()
        val added = (1..rows).sumOf { cents(it).toLong() }
        for (again in listOf("", " again")) timed("bank file CAMT, $rows payments$again") { runBlocking { bank.importCamt(app, camt.toByteArray()) } }
        assertEquals("each once", before + rows, lines())
        for (again in listOf("", " again")) timed("bank file CSV, $rows payments$again") { runBlocking { bank.parseCsv(csv.toByteArray()).let { bank.importCsv(app, it, bank.guessMapping(it.header)!!) } } }
        assertEquals("each once", before + 2 * rows, lines()); assertEquals("exact sum in cents", money + 2 * added, sum("bank_lines", "amount").toLong())
        println("LARGE bank lines ${lines()}, sum ${sum("bank_lines", "amount")}")
        val list = de.chc.rechnung.umstieg.TabellenImport; val n = 2000
        fun table(text: String) = de.chc.rechnung.umstieg.TabellenLeser.read(text.toByteArray(), "TEST.csv")
        val people = table("Kundennummer;Name;Straße;PLZ;Ort\n" + (1..n).joinToString("") { "L$it;TEST Neu $it;TEST-Weg $it;12345;TEST-Dorf\n" })
        val old = table("Rechnungsnummer;Datum;Kunde;Betrag (brutto);Bezahlt\n" + (1..n).joinToString("") { "TEST-L$it;02.12.2026;TEST Neu $it;100,00;40,00\n" })
        for ((art, t) in listOf(de.chc.rechnung.umstieg.TabellenImport.Art.KUNDEN to people, de.chc.rechnung.umstieg.TabellenImport.Art.RECHNUNGEN to old)) for (again in listOf("", " again")) {
            val v = timed("list ${art.plural}, $n rows, preview$again") { runBlocking { list.preview(app, art, t, list.guess(art, t.header)) } }
            timed("list ${art.plural}, $n rows, store$again") { runBlocking { list.apply(app, v, emptySet()) } }
        }
        println("LARGE after the lists: ${count("customers")} contacts, ${count("invoices")} invoices, ${count("payments")} payments, paid ${sum("payments", "amount")}")
        assertEquals("customers, invoices, payments", "$n $n $n", listOf("customers WHERE name LIKE 'TEST Neu %'", "invoices WHERE invoiceNumber LIKE '%TEST-L%'", "payments WHERE amount = 40").joinToString(" ") { count(it) })
    }
}

/** With real drawing, otherwise there are no PDFs. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LargePdfTest : Large() {
    @Test fun aMonthWithPdfs() {
        val zip = File(app.cacheDir, "large.zip")
        runCatching { runBlocking { de.chc.rechnung.print.InvoiceRenderDataLoader.renderPdf(app, one("SELECT id FROM invoices WHERE invoiceNumber IS NOT NULL LIMIT 1").toLong()) } }.onFailure { println("LARGE PDF: $it") }.onSuccess { println("LARGE one PDF: ${it?.size} bytes") }
        timed("export of a month with PDFs") { runBlocking { TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), "2026-06"), TaxAdvisorExport.Options(), zip) { id -> de.chc.rechnung.print.InvoiceRenderDataLoader.renderPdf(app, id) } } }
        println("LARGE with PDFs: ${java.util.zip.ZipFile(zip).use { z -> z.entries().asSequence().count { it.name.endsWith(".pdf") } }} of ${one("SELECT COUNT(*) FROM invoices WHERE invoiceDate BETWEEN ${LocalDate.of(2026, 6, 1).toEpochDay()} AND ${LocalDate.of(2026, 6, 30).toEpochDay()}")} invoices, ${zip.length() / 1024} KB")
    }
}
