package de.chc.rechnung.exm

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.load.TenYearData
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** Runs in an OLD version: a TEST business written by its own code, its database, files, settings, two backups and its figures. */
@RunWith(AndroidJUnit4::class)
class ExmMakeOldData {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val out = File(System.getenv("EXM_OUT")!!)

    @Test fun write(): Unit = runBlocking {
        out.deleteRecursively(); out.mkdirs()
        GuideSeed.base(app) // company, template, catalogs, as in the released load test
        app.settingsRepository.save(GuideSeed.COMPANY.copy(businessName = "TEST Betrieb alt", isKleinunternehmer = false))
        app.settingsRepository.setUiChoice("TEST_choice", "alt")
        TenYearData.fill(app, TenYearData.Scale(customers = 300, suppliers = 30, products = 60, invoices = 1200, orders = 400, offers = 200, projects = 80,
            timeEntries = 1500, receipts = 400, bankLines = 2500, receivedInvoices = 60, purchaseOrders = 100, appointments = 400))
        variety(900)
        val db = app.database.openHelper.writableDatabase
        val filled = fillEmptyTables(db)
        listOf("belege", "scans", "issued", "vordruck", "incoming", "imported_invoices", "vordruck_backgrounds").forEachIndexed { i, d ->
            File(app.filesDir, d).mkdirs(); File(app.filesDir, "$d/TEST-$i.jpg").writeBytes(Random(i).nextBytes(2_000 + i)) }

        // From 771 on: unfinished input as the app keeps it, one file per form type (folder with files the app of 771 wrote).
        System.getenv("EXM_UNFINISHED")?.let { from -> File(from).listFiles()!!.forEach { it.copyTo(File(app.filesDir, "unfinished/${it.name.substringBefore('-')}.bin").apply { parentFile!!.mkdirs() }) } }

        File(out, "figures").mkdirs()
        figures(app).forEach { (k, v) -> File(out, "figures/$k.txt").writeText(v) }
        File(out, "rows").mkdirs()
        var n = 0
        for (t in tables(db)) { val c = columns(db, t); val r = rows(db, t, c); n += r.size; File(out, "rows/$t.txt").writeText(c.joinToString(",") + "\n" + r.joinToString("\n")) }
        File(out, "files.txt").writeText(files(app.filesDir).entries.joinToString("\n") { "${it.key} ${it.value}" })
        File(out, "settings.json").writeText(app.settingsRepository.exportRaw().toString())
        backup(null, "backup.zip"); backup("TEST-passwort-123", "backup.rabk")
        // Closed as the app leaves it, then the whole data folder: what an update over it finds.
        db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val version = db.version
        AppDatabase.closeAndReset()
        app.dataDir.listFiles()!!.filter { it.name in setOf("databases", "files", "shared_prefs") }.forEach { it.copyRecursively(File(out, "data/${it.name}")) }
        println("EXM made: schema $version, ${tables0()} tables, $n rows, filled by hand: $filled")
    }

    private fun tables0() = File(out, "rows").list()!!.size

    /** collect/encode in 768 and 769, writeChecked in 770. */
    private suspend fun backup(password: String?, name: String) {
        val contents = BackupService.collect(app)
        val m = BackupService::class.java.methods.firstOrNull { it.name == "encode" }
        if (m != null) File(out, name).writeBytes(m.invoke(BackupService, contents, password) as ByteArray)
        else BackupService::class.java.methods.first { it.name == "writeChecked" && it.parameterCount == 4 }.invoke(BackupService, contents, File(out, name), password, emptyMap<String, Any>())
    }

    /** Invoices of every kind: tax rates mixed, discount, gross prices, small business, rates, part payments, reversed, cancelled, imported, advance and final. */
    private suspend fun variety(count: Int) {
        val r = Random(41); val db = app.database
        val template = db.invoiceTemplateDao().getDefault()!!.id
        val customers = db.customerDao().getAll().map { it.id }
        var seq = 50_000
        fun <T> List<T>.any() = this[r.nextInt(size)]
        val rates = TaxRateType.values().toList()
        fun line(id: Long, pos: Int, rate: TaxRateType, deducts: Long? = null) = InvoiceLineItem(invoiceId = id, position = pos, description = "TEST Posten $pos; mit \"Zeichen\" & Umlaut ä",
            quantity = listOf(1.0, 0.5, 2.75, 3.333, 12.0, 0.01, 1.8).any() * (if (deducts != null) -1 else 1), unit = listOf("SRM", "Std.", "Stück", "RM").any(),
            unitPriceNet = listOf(r.nextInt(1, 90_000) / 100.0, 100 / 1.19, 0.005, 33.333333, 1234.565).any(), taxRateType = rate, grossPricing = r.nextInt(4) == 0, deductsInvoiceId = deducts)
        suspend fun issue(draft: Invoice, lines: (Long) -> List<InvoiceLineItem>, status: InvoiceStatus = InvoiceStatus.FINALIZED): Long {
            val id = db.invoiceDao().upsert(draft)
            db.invoiceLineItemDao().upsertAll(lines(id))
            seq++
            db.invoiceDao().upsert(draft.copy(id = id, invoiceNumber = "${draft.invoiceDate.year}-$seq", invoiceYear = draft.invoiceDate.year, invoiceSeq = seq, status = status))
            return id
        }
        db.withTransaction {
            for (i in 0 until count) {
                val date = LocalDate.of(2019, 1, 3).plusDays(i * 3L)
                val base = Invoice(customerId = customers.any(), templateId = template, invoiceDate = date, performanceDate = date.minusDays(3), status = InvoiceStatus.DRAFT,
                    kleinunternehmerAtIssue = r.nextInt(7) == 0, discountPercent = r.nextInt(0, 11) * 5, installmentCount = listOf(1, 1, 1, 3, 7).any(),
                    installmentInterval = InstallmentInterval.values().toList().any(), paymentType = PaymentType.values().toList().any(),
                    paymentTerms = PaymentTerms.values().toList().any(), firstDueDate = if (r.nextBoolean()) date.plusDays(30) else null, notes = "TEST Notiz\nzweite Zeile | Strich", internalNote = if (i % 9 == 0) "TEST intern $i" else "")
                val lines = { id: Long -> (1..r.nextInt(1, 7)).map { line(id, it, rates.any()) } }
                when (i % 10) {
                    7 -> { // imported
                        db.invoiceDao().upsert(base.copy(invoiceNumber = "Alt $i", status = InvoiceStatus.FINALIZED, isImported = true, importedGrossTotal = r.nextInt(1, 500_000) / 100.0))
                    }
                    8 -> { // cancelled with its Stornorechnung
                        val a = issue(base, lines); val inv = db.invoiceDao().getById(a)!!
                        db.invoiceDao().upsert(inv.copy(status = InvoiceStatus.CANCELLED))
                        issue(base.copy(cancelsInvoiceId = a), { id -> listOf(line(id, 1, TaxRateType.STANDARD)) }, InvoiceStatus.CANCELLED)
                    }
                    9 -> { // advance and final
                        val p1 = issue(base.copy(invoiceKind = InvoiceKind.PARTIAL, partialNo = 1, advanceLabel = "TEST Badsanierung $i"), lines)
                        issue(base.copy(invoiceKind = InvoiceKind.FINAL, advanceGroupId = p1, advanceLabel = "TEST Badsanierung $i", deductionsCombined = i % 20 == 9),
                            { id -> lines(id) + line(id, 9, TaxRateType.STANDARD, p1) })
                    }
                    6 -> db.invoiceDao().upsert(base).let { db.invoiceLineItemDao().upsertAll(lines(it)) } // draft
                    else -> {
                        val id = issue(base, lines)
                        repeat(r.nextInt(0, 4)) { n -> db.paymentDao().upsert(Payment(invoiceId = id, amount = r.nextInt(1, 70_000) / 100.0, date = date.plusDays(8L + n), note = "TEST Rate $n")) }
                        if (i % 10 == 3) { val pid = db.paymentDao().upsert(Payment(invoiceId = id, amount = 19.99, date = date.plusDays(20)))
                            db.paymentDao().upsert(Payment(invoiceId = id, amount = -19.99, date = date.plusDays(21), note = "TEST falsch", reversesPaymentId = pid)) }
                    }
                }
            }
        }
    }

    /** Tables the business above does not use get two rows, so that every table of the version is in the comparison. */
    private fun fillEmptyTables(db: SupportSQLiteDatabase): List<String> {
        val empty = tables(db).filter { t -> db.query("SELECT COUNT(*) FROM `$t`").use { it.moveToFirst(); it.getInt(0) } == 0 }
        db.execSQL("PRAGMA foreign_keys = OFF")
        val triggers = db.query("SELECT name, sql FROM sqlite_master WHERE type='trigger'").use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) } }
        triggers.forEach { db.execSQL("DROP TRIGGER `${it.first}`") }
        for (t in empty) for (i in 1..2) {
            val cols = db.query("PRAGMA table_info(`$t`)").use { c -> buildList { while (c.moveToNext()) add(c.getString(1) to c.getString(2).uppercase()) } }
            db.execSQL("INSERT INTO `$t` (${cols.joinToString { "`${it.first}`" }}) VALUES (${cols.joinToString { "?" }})", cols.map { (n, ty) ->
                when { n == "id" || (n.endsWith("Id") && ty == "INTEGER") -> i.toLong(); n == "valueType" -> CategoryValueType.values()[0].name; n == "interval" -> RecurringInterval.values()[0].name
                    n == "dueRule" -> DueRule.values()[0].name; n in setOf("paymentTerms") -> "DAYS"; n == "paymentType" -> "TRANSFER"; n in setOf("taxRate", "taxRateType") -> "STANDARD"
                    ty == "INTEGER" -> if (n.startsWith("is") || n == "active") 1L else 20_000L + i; ty == "REAL" -> 12.345 * i; else -> "TEST-$n-$i" } }.toTypedArray())
        }
        triggers.forEach { db.execSQL(it.second) }
        db.execSQL("PRAGMA foreign_keys = ON")
        return empty
    }
}
