package de.chc.rechnung.load

import android.os.Bundle
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.domain.BackupManager
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import de.chc.rechnung.belege.KontorBankContract as Bank
import de.chc.verbund.KontorBelegeContract as Bel
import de.chc.verbund.KontorEinkaufContract as Ek
import de.chc.verbund.KontorKontakteContract as Ko
import de.chc.verbund.KontorLagerContract as La
import de.chc.verbund.KontorTermineContract as Te
import de.chc.verbund.KontorZeitenContract as Ze

/** Binder's buffer: 1 MB minus two memory pages, shared by all calls a process has in progress. */
private const val BINDER_BYTES = 1024 * 1024 - 8 * 1024

/**
 * C7 load test: ten years of TEST data, then every list answer of Kontor's provider, the main lists and the exports.
 * Not part of the normal suite (it takes minutes). To run it, remove the @Ignore line and call
 * `./gradlew :app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.load.TenYearLoadTest'`;
 * the tables are written to app/build/load/results.md. Times are from a server JVM with Robolectric, not from a phone.
 */
@Ignore("Load test (minutes). Remove this line to run it; see the class comment.")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TenYearLoadTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val out = StringBuilder()
    private fun line(s: String) { out.appendLine(s); println(s) }

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    private fun <T> timed(label: String, block: () -> T): T {
        val t = System.nanoTime()
        val r = block()
        line("| $label | ${(System.nanoTime() - t) / 1_000_000} ms |")
        return r
    }

    private fun parcelBytes(b: Bundle): Int {
        val p = Parcel.obtain()
        b.writeToParcel(p, 0)
        return p.dataSize().also { p.recycle() }
    }

    private fun measure(name: String, method: String, arg: String?, count: (String) -> Int) {
        val t = System.nanoTime()
        val b = app.contentResolver.call(Verbund.providerUri(app.packageName), method, arg, null)
        val ms = (System.nanoTime() - t) / 1_000_000
        if (b == null) { line("| $name | no answer |  |  |  |  |"); return }
        @Suppress("DEPRECATION")
        val json = b.keySet().mapNotNull { b.get(it) as? String }.joinToString("")
        check(!json.startsWith("{\"error\"")) { "$name: ${json.take(200)}" }
        row(name, count(json), json.length, parcelBytes(b), ms)
    }

    /** The same list as the current module apps read it: page by page ([VerbundPaging]). */
    private fun paged(name: String, method: String, arg: String?, limit: Int, count: (String) -> Int) {
        val t = System.nanoTime()
        var after = 0L; var pages = 0; var rows = 0; var largest = 0
        while (true) {
            val b = app.contentResolver.call(Verbund.providerUri(app.packageName), method, arg, VerbundPaging.extras(after, limit))!!
            val json = b.getString("json")!!
            check(!json.startsWith("{\"error\"")) { "$name: ${json.take(200)}" }
            pages++; rows += count(json); largest = maxOf(largest, parcelBytes(b))
            after = VerbundPaging.next(b) ?: break
        }
        line("| $name | ${"%,d".format(rows)} | $pages | ${"%,d".format(largest / 1024)} KB | ${(System.nanoTime() - t) / 1_000_000} ms |")
    }

    private fun row(name: String, records: Int, chars: Int, bytes: Int, ms: Long?) {
        val per = if (records > 0) bytes.toDouble() / records else 0.0
        val breaksAt = if (records > 1 && per > 0) "%,d".format((BINDER_BYTES / per).toInt()) else "–"
        val verdict = when { bytes > BINDER_BYTES -> "**breaks**"; bytes > BINDER_BYTES / 2 -> "at risk"; else -> "fits" }
        line("| $name | ${"%,d".format(records)} | ${"%,d".format(bytes / 1024)} KB | $verdict | $breaksAt | ${ms?.let { "$it ms" } ?: ""} |")
    }

    private fun array(json: String, key: String? = null): Int {
        val t = json.trim()
        if (t.startsWith("[")) return JSONArray(t).length()
        val o = JSONObject(t)
        if (key != null) return o.getJSONArray(key).length()
        o.optJSONArray("ok")?.let { return it.length() }
        return o.keys().asSequence().mapNotNull { o.optJSONArray(it)?.length() }.sum()
    }

    private fun dao(op: String, build: JSONObject.() -> Unit = {}) = JSONObject().put("op", op).apply(build).toString()

    @Test fun tenYears() = runBlocking {
        line("| Step | Time |"); line("|---|---|")
        GuideSeed.base(app)
        timed("generate ten years of TEST data") { runBlocking { TenYearData.fill(app) } }
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        val db = app.database
        line("| database file | ${app.getDatabasePath("rechnungen.db").length() / 1024 / 1024} MB + WAL ${File(app.getDatabasePath("rechnungen.db").path + "-wal").length() / 1024 / 1024} MB |")

        line("| check: a text of 100,000 characters in a Parcel | ${parcelBytes(Bundle().apply { putString("x", "a".repeat(100_000)) })} bytes |")
        line(""); line("### Answers of Kontor's provider"); line("| Answer | Records | Size | Verdict | Breaks at about | Time |"); line("|---|---|---|---|---|---|")
        val aProject = db.projectDao().getAll().first().id
        val aCustomer = db.customerDao().getAll().first { it.name.startsWith("TEST ") }
        val today = LocalDate.of(2026, 12, 23)

        measure("Zeiten: customers", Ze.CUSTOMERS, null, ::array)
        measure("Zeiten: hourly products", Ze.PRODUCTS_HOURLY, null, ::array)
        measure("Zeiten: offers", Ze.OFFERS, null, ::array)
        measure("Zeiten: orders", Ze.ORDERS, null, ::array)
        measure("Zeiten: invoices", Ze.INVOICES, null, ::array)
        measure("Zeiten: all projects", Ze.DAO, dao(Ze.PROJECTS_ALL), ::array)
        measure("Zeiten: all time entries", Ze.DAO, dao(Ze.ENTRIES_ALL), ::array)
        measure("Zeiten: entries of one project", Ze.DAO, dao(Ze.ENTRIES_FOR_PROJECT) { put("projectId", aProject) }, ::array)
        measure("Einkauf: suppliers", Ek.SUPPLIERS, null, ::array)
        measure("Einkauf: customers", Ek.CUSTOMERS_ONLY, null, ::array)
        measure("Einkauf: articles (bought)", Ek.ARTICLES, null, ::array)
        measure("Einkauf: articles (all)", Ek.ARTICLES, "all", ::array)
        measure("Einkauf: purchase orders", Ek.ORDERS, null, ::array)
        measure("Einkauf: received invoices", Ek.RECEIVED_INVOICES, null, ::array)
        measure("Belege: all receipts", Bel.DAO, dao(Bel.EXPENSES_ALL), ::array)
        measure("Belege: receipts of one year", Bel.DAO, dao(Bel.EXPENSES_BETWEEN) { put("from", "2026-01-01"); put("to", "2026-12-31") }, ::array)
        measure("Belege: all bank lines", Bel.DAO, dao(Bel.BANK_ALL), ::array)
        measure("Belege: open bank lines", Bel.DAO, dao(Bel.BANK_OPEN), ::array)
        val expenseIds = db.expenseDao().getAll().map { it.id }
        measure("Belege: receipt parts for all receipts", Bel.DAO, dao(Bel.LINES_FOR_MANY) { put("ids", JSONArray(expenseIds)) }, ::array)
        measure("Belege: open invoices", Bank.METHOD_OPEN_INVOICES, null, ::array)
        measure("Lager: stock (tracked)", La.STOCK, null, ::array)
        measure("Lager: stock (all)", La.STOCK, "all", ::array)
        val busiest = db.openHelper.readableDatabase.query("SELECT productId FROM stock_movements GROUP BY productId ORDER BY COUNT(*) DESC LIMIT 1")
            .use { if (it.moveToFirst()) it.getLong(0) else 0L }
        measure("Lager: movements of the busiest article", La.MOVEMENTS, busiest.toString(), ::array)
        measure("Lager: reorder suggestion", La.REORDER_SUGGESTION, null, ::array)
        measure("Termine: one week", Te.LIST, Te.rangeJson(Te.Range(today.minusDays(3).toString(), today.plusDays(3).toString())), { array(it, "termine") })
        measure("Termine: one month", Te.LIST, Te.rangeJson(Te.Range(today.minusDays(30).toString(), today.toString())), { array(it, "termine") })
        measure("Termine: one year", Te.LIST, Te.rangeJson(Te.Range(today.minusDays(365).toString(), today.toString())), { array(it, "termine") })
        measure("Termine: customers", Te.CUSTOMERS, null, ::array)
        measure("Termine: links of one customer", Te.LINKS, aCustomer.id.toString(), ::array)
        measure("Termine: workers", Te.WORKERS, null, ::array)
        measure("Kontakte: match a common name", Ko.MATCH, Ko.queryJson(Ko.Query(name = "TEST Mustermann")), ::array)

        line(""); line("### The same lists in pages"); line("| Answer | Records | Pages | Largest page | Time, all pages |"); line("|---|---|---|---|---|")
        val perPage = VerbundPaging.ROWS
        val withLines = VerbundPaging.ROWS_WITH_LINES
        val twoYears = Te.rangeJson(Te.Range(today.minusDays(365).toString(), today.plusYears(1).toString()))
        paged("Belege: all bank lines", Bel.DAO, dao(Bel.BANK_ALL), perPage, ::array)
        paged("Belege: open bank lines", Bel.DAO, dao(Bel.BANK_OPEN), perPage, ::array)
        paged("Belege: all receipts", Bel.DAO, dao(Bel.EXPENSES_ALL), perPage, ::array)
        paged("Zeiten: all time entries", Ze.DAO, dao(Ze.ENTRIES_ALL), perPage, ::array)
        paged("Zeiten: entries of one project", Ze.DAO, dao(Ze.ENTRIES_FOR_PROJECT) { put("projectId", aProject) }, perPage, ::array)
        paged("Zeiten: all projects", Ze.DAO, dao(Ze.PROJECTS_ALL), perPage, ::array)
        paged("Zeiten: orders", Ze.ORDERS, null, perPage, ::array)
        paged("Zeiten: offers", Ze.OFFERS, null, perPage, ::array)
        paged("Zeiten: invoices", Ze.INVOICES, null, perPage, ::array)
        paged("Zeiten: customers", Ze.CUSTOMERS, null, perPage, ::array)
        paged("Einkauf: received invoices", Ek.RECEIVED_INVOICES, null, withLines, ::array)
        paged("Einkauf: purchase orders", Ek.ORDERS, null, withLines, ::array)
        paged("Einkauf: customers", Ek.CUSTOMERS_ONLY, null, perPage, ::array)
        paged("Einkauf: suppliers", Ek.SUPPLIERS, null, perPage, ::array)
        paged("Termine: two years around today", Te.LIST, twoYears, withLines, { array(it, "termine") })
        val batches = db.expenseDao().getAll().map { it.id }.chunked(perPage)
        var largest = 0
        for (batch in batches) largest = maxOf(largest, parcelBytes(app.contentResolver.call(
            Verbund.providerUri(app.packageName), Bel.DAO, dao(Bel.LINES_FOR_MANY) { put("ids", JSONArray(batch)) }, null)!!))
        line("| Belege: receipt parts, 200 ids a call | | ${batches.size} | ${"%,d".format(largest / 1024)} KB | |")

        line(""); line("### Requests from an extra app to Kontor (hand-back of data kept in the app)")
        line("| Request | Records | Size | Verdict | Breaks at about | |"); line("|---|---|---|---|---|---|")
        fun request(name: String, records: Int, req: JSONObject) {
            val s = req.toString()
            row(name, records, s.length, parcelBytes(Bundle().apply { putString("arg", s) }), null)
        }
        val entries = db.timeEntryDao().getAll()
        request("Zeiten: projects and hours", entries.size + db.projectDao().getAll().size,
            JSONObject().put("projects", ZeitenJson.array(db.projectDao().getAll(), ZeitenJson::project)).put("entries", ZeitenJson.array(entries, ZeitenJson::entry)))
        val expenses = db.expenseDao().getAll()
        val bank = db.bankLineDao().getAll()
        request("Belege: receipts and bank lines", expenses.size + bank.size,
            JSONObject().put("expenses", BelegeJson.array(expenses, BelegeJson::expense)).put("bankLines", BelegeJson.array(bank, BelegeJson::bankLine)))

        line(""); line("### Main lists, search, export (database work only, no screen drawing)"); line("| Step | Time |"); line("|---|---|")
        val rows = timed("invoice list: load and build the rows") {
            runBlocking {
                InvoiceListView.rows(db.invoiceDao().observeAll().first(), db.invoiceLineItemDao().observeAll().first(),
                    db.paymentDao().observeAll().first(), db.customerDao().observeAll().first().associate { it.id to it.name }, false, today)
            }
        }
        for (sort in InvoiceListView.Sort.values()) timed("invoice list: sort by ${sort.name.lowercase()}") {
            InvoiceListView.apply(rows, InvoiceListView.View.ALL, sort, true)
        }
        timed("start page summary") { runBlocking { HomeSummary.compute(app, today) } }
        timed("open invoices") { runBlocking { OpenInvoiceList.load(app, today) } }
        val all = timed("customer list") { runBlocking { db.customerDao().observeAll().first() } }
        timed("customer search, one typed word (the Kunden screen filters the loaded list)") {
            all.filter { c -> listOf(c.name, c.city, c.postalCode, c.street, c.email, c.phone, c.customerNumber.orEmpty()).any { it.contains("linden", ignoreCase = true) } }
        }
        timed("tax advisor export: load all invoices") { runBlocking { TaxAdvisorExport.loadAll(app) } }
        val zip = File(app.cacheDir, "load-export.zip")
        val year = TaxAdvisorExport.Period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "2026")
        timed("tax advisor export of one year, without PDFs") {
            runBlocking { TaxAdvisorExport.writeZip(app, year, TaxAdvisorExport.Options(), zip) { null } }
        }
        line("| that ZIP | ${zip.length() / 1024} KB |")
        val json = timed("readable copy inside every backup (daten_lesbar.json)") { runBlocking { BackupManager.buildBackupJson(app) } }
        line("| that JSON | ${"%,d".format(json.length / 1024 / 1024)} million characters |")

        File("build/load").apply { mkdirs() }
        File("build/load/results.md").writeText(out.toString())
    }
}
