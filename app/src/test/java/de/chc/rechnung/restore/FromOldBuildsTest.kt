package de.chc.rechnung.restore

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.ReminderPdfRenderer
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.MainActivity
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.CustomerNumbers
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Rehearsal of the first user's jump from builds 719/720 (schema 24) to today (M, 02.01.2027). The fixtures under
 * `from719/` and `from720/` were written BY those builds (a generator run inside their source: their own functions, their
 * own backup files, one start of their app), with `truth.json` = what they showed. Each case starts today's app on them and
 * compares every row and value, every amount, every file, every setting, and the numbers that come next. TEST data only.
 *
 * One class per case: database and settings store live once per process (forkEvery = 1 gives each class its own).
 */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class FromOldBuild(private val build: String) {
    @get:Rule val compose = createEmptyComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val truth by lazy { JSONObject(text("truth.json")) }
    @Before fun work() = WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())

    private fun bytes(name: String) = javaClass.getResourceAsStream("/from$build/$name")!!.readBytes()
    private fun text(name: String) = bytes(name).decodeToString()
    private fun d(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    /** Install over the old app: its database and files lie where it left them, then today's app starts. */
    protected fun installOver() {
        app.database.close(); AppDatabase.closeAndReset(); app.deleteDatabase(BackupService.DB_NAME)
        for (path in text("geraet-files.txt").lines().filter { it.isNotBlank() }) {
            File(app.filesDir.parentFile, path).apply { parentFile!!.mkdirs(); writeBytes(bytes("geraet/$path")) }
        }
        app.getDatabasePath(BackupService.DB_NAME).apply { parentFile!!.mkdirs(); writeBytes(bytes("geraet/databases/rechnungen.db")) }
        startAndCompare(restored = false)
    }

    /** A new device: today's app, empty, reads the old backup file. */
    protected fun restore(name: String, password: String?) {
        val file = File(app.cacheDir, name).apply { writeBytes(bytes(name)) }
        if (password != null) assertEquals(BackupService.Inspection.NeedsPassword, BackupService.inspect(app, file, null))
        val backup = opened(app, file, password)
        assertEquals(24, backup.manifest.dbVersion)
        assertEquals(true, BackupService.isCompatible(app, backup.manifest))
        runBlocking { BackupService.restore(app, backup) }
        startAndCompare(restored = true)
    }

    private fun startAndCompare(restored: Boolean) {
        ActivityScenario.launch(MainActivity::class.java).use {
            repeat(120) { Thread.sleep(25); compose.waitForIdle() }
            assertEquals("no first-start wizard on an existing business", 0, compose.onAllNodesWithText("Willkommen bei Kontor", substring = true).fetchSemanticsNodes().size)
        }
        // Two jobs a real device runs at this first start, which the app skips under Robolectric: archived copies of the
        // invoices issued before 727, and drafts for recurring invoices (there are none). Robolectric cannot write real
        // PDF files, so the bytes are a stand-in; loading each old invoice and building its e-invoice data is real.
        IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST $id".toByteArray(), false, null) }
        runBlocking { IssuedArchive.archiveMissing(app); assertEquals(0, RecurringInvoices.createDue(app).let { RecurringInvoices.lastCreated.value }) }
        val findings = mutableListOf<String>()
        runBlocking { compareRows(findings, restored); checkArchive(findings); compareSettings(findings); compareAmounts(findings); compareFiles(findings, restored); comparePrints(findings); compareHome(findings); compareNext(findings) }
        findings.forEach { println("REHEARSAL $build ${if (restored) "restore" else "update"}: $it") }
        assertEquals("differences", "", findings.filterNot { it.startsWith("added: ") }.joinToString("\n"))
    }

    private fun rows(table: String): List<Map<String, String?>> = app.database.openHelper.readableDatabase.query("SELECT * FROM `$table` ORDER BY rowid").use { c ->
        buildList { while (c.moveToNext()) add((0 until c.columnCount).associate { c.getColumnName(it) to c.getString(it) }) } }

    private fun compareRows(findings: MutableList<String>, restored: Boolean) {
        val db = app.database.openHelper.readableDatabase
        assertEquals("schema", 45, db.version)
        assertEquals("ok", db.query("PRAGMA integrity_check").use { it.moveToFirst(); it.getString(0) })
        assertEquals("broken links", 0, db.query("PRAGMA foreign_key_check").use { it.count })
        val tables = truth.getJSONObject("tables")
        for (t in tables.keys()) {
            val old = tables.getJSONArray(t)
            val now = rows(t)
            val byId = now.associateBy { it["id"] }
            for (n in 0 until old.length()) {
                val o = old.getJSONObject(n)
                val m = byId[o.getString("id")]
                if (m == null) { findings += "$t ${o.getString("id")}: row gone"; continue }
                for (k in o.keys()) {
                    var was = if (o.isNull(k)) null else o.getString(k)
                    var isNow = m[k]
                    // A restore points stored paths at this device's folder; the part inside the app must stay.
                    if (restored && (k == "attachmentPath" || k == "backgroundImagePath")) { was = was?.substringAfter("/files/"); isNow = isNow?.substringAfter("/files/") }
                    if (k !in m) findings += "$t.$k: column gone" else if (isNow != was) findings += "$t ${o.getString("id")}.$k: $was -> $isNow"
                }
            }
            val oldIds = (0 until old.length()).map { old.getJSONObject(it).getString("id") }.toSet()
            val added = now.filter { it["id"] !in oldIds }
            if (added.isNotEmpty()) findings += (if (t in listOf("customers", "invoices", "invoice_line_items", "payments", "offers", "orders", "reminders", "expenses", "products")) "" else "added: ") +
                "$t: ${added.size} new rows (${added.joinToString { (it["name"] ?: it["label"] ?: it["id"]).toString() }.take(200)})"
        }
    }

    /** Every issued invoice got its archived copy, and none failed. */
    private suspend fun checkArchive(findings: MutableList<String>) {
        val issued = app.database.invoiceDao().getAll().filter { IssuedArchive.isIssued(it) }
        issued.filter { it.issuedPdfSha256 == null || IssuedArchive.readPdf(app, it) == null }.forEach { findings += "no archived copy: ${it.invoiceNumber}" }
        findings += "added: archived copies: ${issued.size}"
        val log = File(app.filesDir, "protokoll/export-protokoll.txt").takeIf { it.isFile }?.readText().orEmpty()
        log.lines().filter { "fehlgeschlagen" in it }.forEach { findings += "log: $it" }
    }

    private suspend fun compareSettings(findings: MutableList<String>) {
        val old = truth.getJSONObject("settings")
        val now = app.settingsRepository.exportRaw()
        for (k in old.keys()) if (old.get(k).toString() != now.opt(k)?.toString()) findings += "setting $k: ${old.get(k)} -> ${now.opt(k)}"
        (now.keys().asSequence().toSet() - old.keys().asSequence().toSet()).sorted().forEach { findings += "added: setting $it = ${now.get(it)}" }
    }

    private suspend fun compareAmounts(findings: MutableList<String>) {
        val db = app.database
        val old = truth.getJSONArray("invoices")
        assertEquals("invoices", old.length(), db.invoiceDao().getAll().size)
        for (n in 0 until old.length()) {
            val o = old.getJSONObject(n)
            val i = db.invoiceDao().getById(o.getLong("id"))!!
            val gross = i.importedGrossTotal?.toBigDecimal() ?: TaxCalculator.totalsFor(i, db.invoiceLineItemDao().getForInvoice(i.id)).grossTotal
            val due = PaymentEvaluator.evaluateInvoice(i, gross, db.paymentDao().getForInvoice(i.id).map { it.amount }, d(1, 15, 2027)).amountDue
            val was = "${if (o.isNull("number")) null else o.getString("number")} ${o.getString("status")} ${o.getString("gross")} open ${o.getString("due")}"
            val isNow = "${i.invoiceNumber} ${i.status} ${gross.setScale(2, RoundingMode.HALF_UP).toPlainString()} open ${due.setScale(2, RoundingMode.HALF_UP).toPlainString()}"
            if (was != isNow) findings += "amount of invoice ${i.id}: $was -> $isNow"
        }
    }

    private fun compareFiles(findings: MutableList<String>, restored: Boolean) {
        val old = truth.getJSONObject("files")
        for (path in old.keys()) {
            // The export log is this device's own record: a restore never brings an old one along.
            if (restored && path.startsWith("protokoll/")) continue
            val f = File(app.filesDir, path)
            if (!f.isFile) { findings += "file gone: $path"; continue }
            val sum = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
            // The export log only grows: what stood there must still stand there.
            if (path.startsWith("protokoll/")) { if (!f.readText().startsWith(text("geraet/files/$path"))) findings += "export log rewritten" }
            else if (sum != old.getString(path)) findings += "file changed: $path"
        }
    }

    /** What an old invoice or reminder says when it is printed again today. */
    private suspend fun comparePrints(findings: MutableList<String>) {
        val db = app.database
        val old = truth.getJSONObject("prints")
        for (key in old.keys().asSequence().toList().sorted()) {
            val (kind, id) = key.split(" ")
            val now = Words().also { sheet ->
                if (kind == "invoice") InvoiceRenderDataLoader.load(app, id.toLong())!!.let { (template, data) -> InvoicePdfRenderer.drawPage(sheet, template, data) }
                else db.reminderDao().getById(id.toLong())!!.let { r -> val (data, before) = ReminderPdfRenderer.load(app, r); ReminderPdfRenderer.draw(sheet, r, data, before) }
            }.words()
            // Reminder letters have had a new first sentence since 772; every other word must be the old one.
            val was = if (kind == "reminder") withTheSentenceOf772(old.getString(key)) else old.getString(key)
            if (now != was) findings += "print $key:\n   was: ${old.getString(key)}\n   now: $now"
        }
    }

    private fun withTheSentenceOf772(old: String) = old
        .replace("ist bis heute keine vollständige Zahlung eingegangen.", "fehlen uns noch Zahlungen von Ihnen.")
        .replace("konnten wir", "fehlen uns")
        .replace("noch keinen vollständigen Zahlungseingang", "weiterhin Zahlungen")
        .replace(Regex("(\\d\\d\\.\\d\\d\\.\\d{4}) feststellen\\."), "$1.")

    /** The figures of the start page and the § 19 turnover. */
    private suspend fun compareHome(findings: MutableList<String>) {
        val old = truth.getJSONObject("home")
        fun money(v: java.math.BigDecimal) = v.setScale(2, RoundingMode.HALF_UP).toPlainString()
        for (day in listOf(d(12, 31), d(1, 15, 2027))) {
            val s = HomeSummary.compute(app, day)
            val k = KleinunternehmerLimit.compute(app.database, day)
            val now = mapOf("offen" to "${s.openInvoices.size} Rechnungen ${money(s.openAmount)}", "überfällig" to "${s.overdue.size} Rechnungen ${money(s.overdueAmount)}",
                "Umsatz" to money(s.revenueThisYear), "§ 19" to "${money(k.thisYear)} / Vorjahr ${money(k.lastYear)}")
            for ((what, isNow) in now) {
                val was = old.getString("$day $what")
                // With instalments, only what is due counts as overdue since 772: that figure may only get smaller.
                if (what == "überfällig") findings += "added: $day $what: $was -> $isNow"
                else if (was != isNow) findings += "start page $day $what: $was -> $isNow"
            }
        }
    }

    /** The same steps in the same order as the old build took after its backup. */
    private suspend fun compareNext(findings: MutableList<String>) {
        val db = app.database
        val next = truth.getJSONObject("next")
        fun same(key: String, isNow: String?) { if (next.getString(key) != isNow) findings += "next $key: ${next.getString(key)} -> $isNow" }
        same("invoice2026", app.invoiceRepository.previewNextNumber(d(12, 31)))
        same("invoice2027", app.invoiceRepository.previewNextNumber(d(1, 4, 2027)))
        same("customer", CustomerNumbers.nextFree(db))
        val anna = db.customerDao().getAll().first { it.customerNumber == "10101" }.id
        val series = app.settingsRepository.settingsFlow.first().numberSeriesCode
        for ((key, day) in listOf("2026" to d(12, 31), "2027" to d(1, 4, 2027))) {
            val draft = app.offerRepository.newDraft(anna, day)
            val offer = app.offerRepository.saveDraft(draft, listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche ofenfertig", quantity = 1.0, unit = "Ster", unitPriceNet = 109.90, taxRateType = TaxRateType.REDUCED)))
            same("offer$key", app.offerRepository.finalize(offer, day).offerNumber)
            val order = app.orderRepository.save(Order(customerId = anna, orderDate = day, notes = "TEST Auftrag", bestaetigtAt = null, geliefertAt = null),
                listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Eiche ofenfertig", quantity = 2.0, unit = "Ster", unitPriceNet = 105.0, taxRateType = TaxRateType.REDUCED)))
            same("deliveryNote$key", app.orderRepository.deliveryNoteNumber(order, series, day))
        }
        // The cash invoice is the one the old build cancelled.
        val cash = db.invoiceDao().getAll().single { it.status == InvoiceStatus.FINALIZED && it.paymentType.name == "CASH" }
        same("storno2026", db.invoiceDao().getById(app.invoiceRepository.cancelWithStornoInvoice(cash.id, d(12, 31)))!!.invoiceNumber)
        val again = db.invoiceDao().getAll().first { it.status == InvoiceStatus.DRAFT }
        same("firstInvoice2027", app.invoiceRepository.finalize(again.id, d(1, 4, 2027)).invoiceNumber)
    }
}

class UpdateFrom719Test : FromOldBuild("719") { @Test fun installedOver() = installOver() }
class UpdateFrom720Test : FromOldBuild("720") { @Test fun installedOver() = installOver() }
class RestoreOf719Test : FromOldBuild("719") { @Test fun plainBackup() = restore("sicherung.zip", null) }
class RestoreOf720Test : FromOldBuild("720") { @Test fun plainBackup() = restore("sicherung.zip", null) }
class RestoreOf720WithPasswordTest : FromOldBuild("720") { @Test fun lockedBackup() = restore("sicherung.rabk", "TEST-Passwort-2026") }

/** Every word a renderer draws, in order. */
private class Words : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
    val out = StringBuilder()
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) { out.append(text).append(' ') }
    override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) { out.append(text, start, end).append(' ') }
    override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) { out.append(text, start, end).append(' ') }
    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) { out.append(text, index, count).append(' ') }
    fun words() = out.toString().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
