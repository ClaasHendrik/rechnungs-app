package de.chc.rechnung.load

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.ui.BelegeScreen
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.CustomersScreen
import de.chc.rechnung.ui.screens.HomeScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.InvoicesScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.screens.OffersScreen
import de.chc.rechnung.ui.screens.OrdersScreen
import de.chc.rechnung.ui.screens.ProductsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.ui.ZeitenScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate

/**
 * "Lean and fast", measured: a TEST business after five years, then the start page, the big lists, search, opening
 * and saving an invoice, backup, restore and the tax advisor's CSV export. Three runs each, median; beside the time
 * the queries and rows the database handed out ([CountingDatabase]). [quarter] is the same business after 15 months,
 * so that growth shows.
 *
 * Not part of the normal suite (minutes). To run it:
 * `KONTOR_LOAD=1 ./gradlew :app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.load.LeanFast*' --rerun`.
 * The tables are written to app/build/load/lean-<name>.md. Times come from a server JVM with Robolectric, not a
 * phone: compare them with each other, not with what a user would wait.
 */
abstract class LeanFast(private val name: String, private val part: Int) {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val out = StringBuilder()
    private val causes = StringBuilder()
    private var screen by mutableStateOf<(@Composable () -> Unit)?>(null)

    @Before fun init() {
        assumeTrue(System.getenv("KONTOR_LOAD") != null)
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    private fun scale(): TenYearData.Scale {
        fun n(full: Int) = full / part
        val days = 1825 / part
        return TenYearData.Scale(
            customers = n(600), suppliers = n(60), products = n(300), invoices = n(6000), orders = n(2000), offers = n(1500),
            projects = n(300), timeEntries = n(8000), receipts = n(3000), bankLines = n(10_000), receivedInvoices = n(500),
            purchaseOrders = n(400), appointments = n(2500), days = days, start = LocalDate.now().minusDays(days.toLong()),
        )
    }

    private class Run(val ms: Long, val complete: Long, val queries: Long, val rows: Long)

    /** [block] three times; the median time, and the counts of that run. The statements of the last run are kept. */
    private fun measure(label: String, reset: () -> Unit = {}, block: () -> Unit) {
        val runs = try { (1..3).map {
            reset()
            settle()
            CountingDatabase.reset()
            val t = System.nanoTime()
            block()
            val shown = System.nanoTime()
            val done = maxOf(shown, settle())
            Run((shown - t) / 1_000_000, (done - t) / 1_000_000, CountingDatabase.queries.get(), CountingDatabase.rows.get())
        } } catch (e: Throwable) {
            out.appendLine("| $label | FAILED: ${e.javaClass.simpleName} ${e.message?.take(120)?.replace('\n', ' ')} | | | | |")
            write()
            return
        }
        val m = runs.sortedBy { it.ms }[1]
        out.appendLine("| $label | ${m.ms} | ${runs.minOf { it.ms }}–${runs.maxOf { it.ms }} | ${runs.map { it.complete }.sorted()[1]} | ${m.queries} | ${m.rows} |")
        println(out.lines().dropLast(1).last())
        causes.appendLine("### $label")
        CountingDatabase.statements.entries.sortedByDescending { it.value.second.get() + it.value.first.get() * 10 }.take(8).forEach {
            causes.appendLine("- ${it.value.first.get()}× / ${it.value.second.get()} rows: ${it.key.take(170)}")
        }
        write()
    }

    private fun write() {
        File("build/load").apply { mkdirs() }
        File("build/load/lean-$name.md").writeText("| Step | Shown after, median ms | Range ms | All loaded after, median ms | Queries | Rows |\n|---|---|---|---|---|---|\n$out\n$causes")
    }

    /**
     * Lets work that is still running (other threads, then the screen) come to rest and says when the database was
     * last asked. No short time limit: in this harness a screen that asks once per row needs one turn of the main
     * thread for each answer, and a wait that gives up would count only the first of them.
     */
    private fun settle(): Long {
        var last = -1L
        var changed = System.nanoTime()
        val end = System.nanoTime() + 900_000_000_000L
        while (System.nanoTime() - changed < 500_000_000L) {
            check(System.nanoTime() < end) { "still loading after 15 minutes" }
            compose.waitForIdle(); ShadowLooper.idleMainLooper(); Thread.sleep(1)
            val now = CountingDatabase.rows.get() + CountingDatabase.queries.get()
            if (now != last) { last = now; changed = System.nanoTime() }
        }
        return changed
    }

    private fun await(what: SemanticsMatcher) = compose.waitUntil(120_000) {
        ShadowLooper.idleMainLooper()
        compose.onAllNodes(what, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** A screen from nothing until it shows [marker]. */
    private fun opens(label: String, marker: SemanticsMatcher, content: @Composable () -> Unit) =
        measure(label, reset = { screen = null }) { screen = content; await(marker) }

    private val test = hasText("TEST ", substring = true)

    @Test fun measureAll() {
        runBlocking { GuideSeed.base(app) }
        CountingDatabase.install(app)
        val t = System.nanoTime()
        runBlocking { TenYearData.fill(app, scale()) }
        println("generated in ${(System.nanoTime() - t) / 1_000_000_000} s")
        val db = app.database
        out.appendLine("| database file (with WAL) | ${(app.getDatabasePath("rechnungen.db").length() + File(app.getDatabasePath("rechnungen.db").path + "-wal").length()) / 1024 / 1024} MB | | | | |")
        val today = LocalDate.now()
        val invoice = runBlocking { db.invoiceDao().observeAll().first().first() }
        val lastCustomer = runBlocking { db.customerDao().getAll().filter { it.name.startsWith("TEST ") }.maxByOrNull { it.id }!! }

        compose.setContent { RechnungTheme { screen?.invoke() } }

        measure("start page: the figures (HomeSummary)") { runBlocking { HomeSummary.compute(app, today) } }
        opens("start page: screen", test) {
            HomeScreen(onNewInvoice = {}, onNewCustomer = {}, onNewOffer = {}, onNewOrder = {}, onOpenInvoice = {}, onOpenDraft = {}, onOpenOrder = {}, onOpenOffer = {}, onOpenBackup = {})
        }
        opens("invoice list", test) { InvoicesScreen(onOpenInvoice = {}) }
        opens("open items", test) { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) }
        opens("customer list", test) { CustomersScreen(onOpenCustomer = {}, onOpenHistory = {}) }
        measure("customer search (screen already open)", reset = {
            screen = { CustomersScreen(onOpenCustomer = {}, onOpenHistory = {}) }; await(test)
            compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("")
        }) {
            compose.onAllNodes(hasSetTextAction())[0].performTextReplacement(lastCustomer.customerNumber!!)
            await(hasText(lastCustomer.name, substring = true))
        }
        opens("article list", test) { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}) }
        opens("order list", test) { OrdersScreen(onOpenOrder = {}) }
        opens("offer list", test) { OffersScreen(onOpenOffer = {}) }
        opens("receipts", test) { BelegeScreen(onBack = {}, onOpenExpense = {}, onOpenStatement = {}) }
        opens("time tracking", test) { ZeitenScreen(onBack = {}, onOpenProject = {}, onNewProject = {}, onNewEntry = {}) }
        opens("one invoice (preview)", hasText(invoice.invoiceNumber ?: "TEST ", substring = true)) { InvoicePreviewScreen(invoiceId = invoice.id, onBack = {}) }
        screen = null

        val source = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(invoice.id)!! }
        var draft = 0L
        measure("save a new invoice (draft, ${source.lineItems.size} positions)") {
            draft = runBlocking {
                app.invoiceRepository.saveDraft(source.invoice.copy(id = 0, invoiceNumber = null, invoiceYear = null, invoiceSeq = null,
                    status = de.chc.rechnung.data.InvoiceStatus.DRAFT, cancelsInvoiceId = null), source.lineItems.map { it.copy(id = 0) })
            }
        }
        measure("save the same draft again") {
            runBlocking {
                val d = app.invoiceRepository.getInvoiceWithLineItems(draft)!!
                app.invoiceRepository.saveDraft(d.invoice, d.lineItems.map { it.copy(id = 0) })
            }
        }

        measure("tax advisor CSV export, one year, no PDFs") {
            runBlocking {
                TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(today.minusDays(364), today, "TEST"), TaxAdvisorExport.Options(), File(app.cacheDir, "lean.zip")) { null }
            }
        }

        var backup: File? = null
        measure("backup (local)", reset = { BackupService.localDir(app).deleteRecursively() }) {
            val r = runBlocking { BackupService.run(app, force = true, manual = true) }
            check(r !is BackupService.RunResult.Failed) { (r as BackupService.RunResult.Failed).message }
            backup = BackupService.listLocalBackups(app).first()
        }
        val file = backup!!.copyTo(File(app.cacheDir, "lean-" + backup!!.name), overwrite = true)
        out.appendLine("| backup file | ${file.length() / 1024} KB | | | | |")
        measure("restore", reset = { CountingDatabase.install(app) }) {
            runBlocking {
                when (val read = BackupService.inspect(app, file, BackupConfig(app).password)) {
                    is BackupService.Inspection.Ok -> read.contents.use { BackupService.restore(app, it) }
                    else -> error("backup not readable: $read")
                }
            }
        }
        // Counted for the restore: what is read before the database is replaced (the safety copy of what is there).
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class LeanFastFiveYearsLoadTest : LeanFast("five-years", 1)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class LeanFastQuarterLoadTest : LeanFast("quarter", 4)
