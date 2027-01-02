package de.chc.rechnung.rehearsal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.ReminderPdfRenderer
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.MainActivity
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.InstallmentInterval
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.CustomerNumbers
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Rehearsal of the update from builds 719/720 (M, 02.01.2027). Runs INSIDE the old code (git worktree): TEST data made with
 * that version's own functions, its own backup files, its database and files as they lie on the device, and `truth.json` =
 * what that version shows. Invented data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OldBuildGenerator {
    @get:Rule val compose = createEmptyComposeRule()
    @Before fun work() = WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun d(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)
    /** A real, tiny JPEG; the tail makes every file different, so a mix-up shows. */
    private fun photo(tag: String) = java.util.Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAAMCAgICAgMCAgIDAwMDBAYEBAQEBAgGBgUGCQgKCgkICQkKDA8MCgsOCwkJDRENDg8QEBEQCgwSExIQEw8QEBD/" +
            "yQALCAABAAEBAREA/8wABgAQEAX/2gAIAQEAAD8A0s8g/9k=") + "TEST-$tag".toByteArray()

    @Test fun write(): Unit = runBlocking {
        val db = app.database
        GuideSeed.base(app)
        val s = app.settingsRepository
        s.save(s.settingsFlow.first().copy(businessName = "TEST Brennholz Muster", ownerName = "TEST Max", landingPage = "HOME"))
        s.saveConsent(LegalTexts.VERSION)
        s.saveDatev(DatevSettings(beraterNr = "11111", mandantNr = "22222"))
        db.customerDao().getAll().filter { !it.name.startsWith("TEST") }.forEach { db.customerDao().upsert(it.copy(name = "TEST " + it.name)) }
        val anna = GuideSeed.addCustomer(app, Customer(customerNumber = "10101", name = "TEST Anna Holz ä€ß", street = "Testweg", houseNumber = "3a", postalCode = "01067", city = "Testdorf", email = "test@example.org", phone = "+49 100 0000001"))
        val firma = GuideSeed.addCustomer(app, Customer(customerNumber = "10102", name = "TEST Firma Ofenbau GmbH", street = "Teststraße", houseNumber = "9", postalCode = "29999", city = "Musterdorf", taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS))

        suspend fun issue(customer: Long, qty: Double, day: LocalDate, change: suspend (de.chc.rechnung.data.Invoice) -> de.chc.rechnung.data.Invoice = { it }): Long {
            val id = GuideSeed.draft(app, customer, qty)
            val draft = db.invoiceDao().getWithLineItems(id)!!
            app.invoiceRepository.saveDraft(change(draft.invoice), draft.lineItems)
            return app.invoiceRepository.finalize(id, day).id
        }
        suspend fun pay(invoice: Long, amount: Double, day: LocalDate, note: String) = app.invoiceRepository.addPayment(invoice, amount, day, note)
        suspend fun gross(id: Long) = db.invoiceDao().getWithLineItems(id)!!.let { TaxCalculator.totalsFor(it.invoice, it.lineItems).grossTotal }

        // Invoices in all states. Kleinunternehmer.
        val overdue = issue(anna, 3.0, d(10, 5))
        val part = issue(firma, 2.5, d(10, 20))
        pay(part, 100.0, d(10, 28), "TEST Teilzahlung 1"); pay(part, 33.33, d(11, 30), "TEST Teilzahlung 2")
        val paid = issue(anna, 1.75, d(11, 2))
        pay(paid, gross(paid).toDouble(), d(11, 9), "TEST voll bezahlt")
        val over = issue(firma, 1.0, d(11, 3))
        pay(over, gross(over).toDouble() + 5.0, d(11, 10), "TEST zu viel")
        val toCancel = issue(anna, 2.0, d(11, 5))
        app.invoiceRepository.cancelWithStornoInvoice(toCancel, d(11, 6))
        val cash = issue(anna, 1.25, d(11, 12)) { it.copy(paymentTerms = PaymentTerms.CASH_ON_DELIVERY, paymentType = PaymentType.CASH) }
        val rates = issue(firma, 7.0, d(11, 16)) { it.copy(installmentCount = 3, installmentInterval = InstallmentInterval.MONTHLY, firstDueDate = d(11, 30)) }
        pay(rates, 150.0, d(12, 1), "TEST 1. Rate")
        val discount = issue(anna, 3.3, d(11, 20)) {
            it.copy(discountPercent = 10, deliveryAddressEnabled = true, deliveryName = "TEST Hütte", deliveryStreet = "Waldrand", deliveryHouseNumber = "2", deliveryPostalCode = "29998", deliveryCity = "Beispielstadt", notes = "TEST Notiz ä€")
        }
        // One invoice with VAT (the user is Kleinunternehmer; this covers the other arithmetic).
        s.save(s.settingsFlow.first().copy(isKleinunternehmer = false))
        val vat = issue(firma, 4.5, d(11, 25))
        pay(vat, 200.0, d(12, 2), "TEST Anzahlung")
        s.save(s.settingsFlow.first().copy(isKleinunternehmer = true))
        // A reprint of an issued invoice must not change when the customer moves afterwards.
        db.customerDao().getById(anna)!!.let { db.customerDao().upsert(it.copy(street = "Neuer Testweg", houseNumber = "7")) }
        // Two reminders on the overdue one, one on the part-paid one.
        Reminders.create(app, overdue, d(11, 1), 7, 0.0)
        Reminders.create(app, overdue, d(11, 20), 7, 5.0)
        Reminders.create(app, part, d(12, 10), 10, 2.5)
        // Drafts stay drafts.
        GuideSeed.draft(app, anna, 2.0)
        app.invoiceRepository.duplicateAsDraft(discount, d(12, 20))

        // Old invoices entered afterwards (with a scan), open and paid.
        val altOpen = ImportedInvoices.create(app, anna, "TEST-2025-017", d(12, 3, 2025), 240.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, d(12, 10, 2025), null)
        ImportedInvoices.create(app, firma, "TEST-2025-018", d(12, 4, 2025), 99.95, 14, ImportedInvoices.PaidState.PARTIAL, 40.0, d(12, 11, 2025), null)
        val scan = File(app.filesDir, "imported/TEST-scan.jpg").apply { parentFile!!.mkdirs(); writeBytes(photo("scan")) }
        db.invoiceDao().getById(altOpen)!!.let { db.invoiceDao().upsert(it.copy(attachmentPath = scan.absolutePath)) }
        // Own form (photo behind the print).
        val form = File(app.filesDir, "vordruck/TEST-vordruck.jpg").apply { parentFile!!.mkdirs(); writeBytes(photo("vordruck")) }
        db.invoiceTemplateDao().observeAll().first().last().let { db.invoiceTemplateDao().upsert(it.copy(backgroundImagePath = form.absolutePath)) }

        // Offers: finalized, accepted, rejected, draft; one turned into an invoice draft.
        suspend fun offer(customer: Long, qty: Double, day: LocalDate): Long {
            val draft = app.offerRepository.newDraft(customer, day).copy(introText = "TEST Angebot $qty")
            return app.offerRepository.saveDraft(draft, listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche ofenfertig", quantity = qty, unit = "Ster", unitPriceNet = 109.90, taxRateType = TaxRateType.REDUCED)))
        }
        val open = offer(anna, 2.0, d(11, 2)); app.offerRepository.finalize(open, d(11, 2))
        val yes = offer(firma, 5.0, d(11, 3)); app.offerRepository.finalize(yes, d(11, 3)); app.offerRepository.markAccepted(yes, d(11, 8))
        app.offerRepository.convertToInvoice(yes, d(11, 9))
        val no = offer(anna, 1.0, d(11, 4)); app.offerRepository.finalize(no, d(11, 4)); app.offerRepository.markRejected(no, d(11, 12))
        offer(firma, 9.0, d(12, 1))
        // Orders, one with a delivery note.
        suspend fun order(customer: Long, day: LocalDate) = app.orderRepository.save(
            Order(customerId = customer, orderDate = day, notes = "TEST Auftrag", bestaetigtAt = null, geliefertAt = null),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Eiche ofenfertig", quantity = 2.0, unit = "Ster", unitPriceNet = 105.0, taxRateType = TaxRateType.REDUCED)))
        val o1 = order(anna, d(11, 3))
        app.orderRepository.deliveryNoteNumber(o1, s.settingsFlow.first().numberSeriesCode, d(11, 4))
        order(firma, d(12, 15))

        // Receipts with photos, a bank statement, a received e-invoice.
        for ((i, e) in listOf(
            Expense(date = d(11, 7), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL", note = "TEST Notiz"),
            Expense(date = d(12, 14), supplier = "TEST Baumarkt", gross = 49.99, category = "TOOLS", paidWith = "BANK"),
        ).withIndex()) {
            val id = Belege.saveExpense(app, e, null)
            val name = "beleg_${id}_test.jpg"
            Belege.file(app, name).writeBytes(photo("beleg$i"))
            db.expenseDao().let { it.upsert(it.getById(id)!!.copy(fileName = name)) }
        }
        Belege.file(app, "kontoauszug_2026-11_test.pdf").writeBytes("%PDF-1.4 TEST".toByteArray())
        db.bankStatementDao().upsert(BankStatement(year = 2026, month = 11, fileName = "kontoauszug_2026-11_test.pdf"))
        ReceivedInvoices.add(app, javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "TEST-Eingangsrechnung.xml")

        // The app is used once as it is (its own start-up jobs run), then it is backed up.
        ActivityScenario.launch(MainActivity::class.java).use { repeat(80) { Thread.sleep(25); compose.waitForIdle() } }

        // ---------------- what this version wrote and shows ----------------
        val out = File("build/rehearsal").apply { deleteRecursively(); mkdirs() }
        val contents = BackupService.collect(app)
        File(out, "sicherung.zip").writeBytes(BackupService.encode(contents, null))
        File(out, "sicherung.rabk").writeBytes(BackupService.encode(contents, "TEST-Passwort-2026"))
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val device = File(out, "geraet")
        for (dir in listOf("databases", "files", "shared_prefs")) {
            val from = if (dir == "databases") app.getDatabasePath(BackupService.DB_NAME).parentFile!! else File(app.filesDir.parentFile, dir)
            if (from.isDirectory) from.copyRecursively(File(device, dir), overwrite = true)
        }

        val truth = JSONObject()
        val tables = JSONObject()
        val sql = db.openHelper.readableDatabase
        val names = sql.query("SELECT name FROM sqlite_master WHERE type='table'").use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            .filter { it !in setOf("android_metadata", "room_master_table", "sqlite_sequence") }
        for (t in names) tables.put(t, sql.query("SELECT * FROM `$t` ORDER BY rowid").use { c ->
            JSONArray().also { rows -> while (c.moveToNext()) rows.put(JSONObject().also { r -> for (i in 0 until c.columnCount) r.put(c.getColumnName(i), c.getString(i) ?: JSONObject.NULL) }) }
        })
        truth.put("tables", tables).put("dbVersion", sql.version).put("settings", s.exportRaw())
        truth.put("invoices", JSONArray().also { list ->
            for (i in db.invoiceDao().observeAll().first().sortedBy { it.id }) {
                val lines = db.invoiceLineItemDao().getForInvoice(i.id)
                val totals = TaxCalculator.totalsFor(i, lines)
                val gross = i.importedGrossTotal?.toBigDecimal() ?: totals.grossTotal
                val state = PaymentEvaluator.evaluateInvoice(i, gross, db.paymentDao().getForInvoice(i.id).map { it.amount }, d(1, 15, 2027))
                list.put(JSONObject().put("id", i.id).put("number", i.invoiceNumber ?: JSONObject.NULL).put("status", i.status.name)
                    .put("gross", gross.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                    .put("due", state.amountDue.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()))
            }
        })
        truth.put("files", JSONObject().also { f ->
            app.filesDir.walkTopDown().filter { it.isFile }.map { it.relativeTo(app.filesDir).invariantSeparatorsPath to it }
                .filter { (p, _) -> listOf("datastore/", "backups/", "restore").none { p.startsWith(it) } && !p.startsWith("profile") }
                .forEach { (p, file) -> f.put(p, MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }) }
        })
        // Every word each issued invoice and each reminder prints.
        truth.put("prints", JSONObject().also { prints ->
            for (i in db.invoiceDao().observeAll().first().sortedBy { it.id }.filter { it.status != de.chc.rechnung.data.InvoiceStatus.DRAFT && !it.isImported }) {
                val (template, data) = InvoiceRenderDataLoader.load(app, i.id)!!
                prints.put("invoice ${i.id}", Words().also { InvoicePdfRenderer.drawPage(it, template, data) }.words())
                for (r in db.reminderDao().getForInvoice(i.id)) {
                    val (letter, before) = ReminderPdfRenderer.load(app, r)
                    prints.put("reminder ${r.id}", Words().also { ReminderPdfRenderer.draw(it, r, letter, before) }.words())
                }
            }
        })
        // The figures of the start page and the § 19 turnover, on a day of 2026 and one of 2027.
        truth.put("home", JSONObject().also { home ->
            for (day in listOf(java.time.LocalDate.of(2026, 12, 31), java.time.LocalDate.of(2027, 1, 15))) {
                val s = de.chc.rechnung.domain.HomeSummary.compute(app, day)
                val k = de.chc.rechnung.domain.KleinunternehmerLimit.compute(db, day)
                home.put("$day offen", "${s.openInvoices.size} Rechnungen ${s.openAmount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()}")
                home.put("$day überfällig", "${s.overdue.size} Rechnungen ${s.overdueAmount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()}")
                home.put("$day Umsatz", s.revenueThisYear.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                home.put("$day § 19", "${k.thisYear.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()} / Vorjahr ${k.lastYear.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()}")
            }
        })
        // What this version would number next. Done after the backup, in a fixed order; the new app repeats it.
        val next = JSONObject()
        next.put("invoice2026", app.invoiceRepository.previewNextNumber(d(12, 31)))
        next.put("invoice2027", app.invoiceRepository.previewNextNumber(d(1, 4, 2027)))
        next.put("customer", CustomerNumbers.nextFree(db))
        val series = s.settingsFlow.first().numberSeriesCode
        for ((key, day) in listOf("2026" to d(12, 31), "2027" to d(1, 4, 2027))) {
            val o = offer(anna, 1.0, day); next.put("offer$key", app.offerRepository.finalize(o, day).offerNumber)
            next.put("deliveryNote$key", app.orderRepository.deliveryNoteNumber(order(anna, day), series, day))
        }
        val storno = app.invoiceRepository.cancelWithStornoInvoice(cash, d(12, 31))
        next.put("storno2026", db.invoiceDao().getById(storno)!!.invoiceNumber)
        next.put("firstInvoice2027", db.invoiceDao().getById(issue(anna, 1.0, d(1, 4, 2027)))!!.invoiceNumber)
        truth.put("next", next)
        File(out, "truth.json").writeText(truth.toString(1))
        println("REHEARSAL invoices=${truth.getJSONArray("invoices").length()} next=$next files=${truth.getJSONObject("files").length()}")
    }
}

/** Every word a renderer draws, in order. */
private class Words : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
    val out = StringBuilder()
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) { out.append(text).append(' ') }
    override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) { out.append(text, start, end).append(' ') }
    override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) { out.append(text, start, end).append(' ') }
    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) { out.append(text, index, count).append(' ') }
    fun words() = out.toString().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
