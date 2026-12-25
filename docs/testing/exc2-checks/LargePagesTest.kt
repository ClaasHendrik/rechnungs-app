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

/** For app/src/test/java/de/chc/rechnung/load (needs TenYearData from there). Runs only with LOAD=1. Ten years of TEST data ([TenYearData]); times are from a server with Robolectric, not from a phone. */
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
        compose.runOnUiThread { page = pages[1].third }; await { there(newest) }
        val search = compose.onAllNodes(hasSetTextAction())
        if (search.fetchSemanticsNodes().isNotEmpty()) { val number = one("SELECT invoiceNumber FROM invoices ORDER BY id LIMIT 1")
            timed("search an old invoice in the list") { search.onFirst().performTextInput(number); await { compose.waitForIdle(); compose.onAllNodes(hasText(number, substring = true)).fetchSemanticsNodes().size > 1 || !there(newest) } } }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LargeBackupTest : Large() {
    private val tables = listOf("invoices", "invoice_line_items", "payments", "customers", "products", "expenses", "expense_lines", "bank_lines", "orders", "offers", "time_entries", "appointments", "received_invoices", "purchase_orders")
    private fun state() = tables.associateWith { count(it) } + mapOf("paid" to one("SELECT ROUND(SUM(amount), 2) FROM payments"), "receipts" to one("SELECT ROUND(SUM(gross), 2) FROM expenses"), "billed" to one("SELECT ROUND(SUM(quantity * unitPriceNet), 2) FROM invoice_line_items"),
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
