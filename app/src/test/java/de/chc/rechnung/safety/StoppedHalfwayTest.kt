/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.safety

import de.chc.rechnung.pakete.PaketKatalog
import de.chc.rechnung.pakete.PaketInstaller
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.DefaultTemplates
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PriceTables
import de.chc.rechnung.domain.UnitSeeds
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.PurchaseOrderStatus
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.Tabelle
import de.chc.rechnung.verbund.KontorTermineHandlers
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorTermineContract as C
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate

/*
 * H4 „all or nothing“: what is left when the app is closed in the middle of saving. A database trigger refuses the
 * second write, so only the first one is stored, as if the process had ended there.
 *
 * Classes named „…Gap“ describe what happens TODAY and is not wanted: they are green now and must be turned round
 * together with the fix (docs/testing/CHC-KON-Ganz-oder-gar-nicht-261224-v1.md). The „…Whole“ classes guard places
 * that are all or nothing already. TEST data only.
 */
private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private val day = LocalDate.of(2026, 12, 2)
private val sql get() = app.database.openHelper.writableDatabase

/** Runs [save] with the write [on] („INSERT ON payments“, optionally with WHEN) refused, then allows it again. */
private suspend fun stoppedAt(on: String, save: suspend () -> Unit) {
    sql.execSQL("CREATE TRIGGER test_stop BEFORE $on BEGIN SELECT RAISE(ABORT, 'TEST stop'); END")
    val e = runCatching { save() }.exceptionOrNull()
    sql.execSQL("DROP TRIGGER test_stop")
    assertTrue("the save was stopped by the trigger, not by something else: $e", generateSequence(e) { it.cause }.any { it.message.orEmpty().contains("TEST stop") })
}

/** A file whose reading ends the save without the save noticing (an Error is not caught as an Exception), like a closed app. */
private fun stoppingFile(): Uri = Uri.parse("content://test/beleg.pdf").also {
    shadowOf(app.contentResolver).registerInputStreamSupplier(it) { object : InputStream() { override fun read(): Int = throw Error("TEST stop") } }
}

// ------------------------------------------------------------------------------------------- invoices and numbers

/** Issuing with „Bar bei Lieferung“ writes number, status and payment: all or nothing. */
@RunWith(AndroidJUnit4::class)
class StopIssueWholeTest {
    @Test fun stoppedIssueLeavesTheDraftAndUsesNoNumber(): Unit = runBlocking {
        GuideSeed.base(app)
        val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
        val dao = app.database.invoiceDao()
        dao.upsert(dao.getById(id)!!.copy(paymentTerms = PaymentTerms.CASH_ON_DELIVERY))
        val expected = app.invoiceRepository.previewNextNumber()
        stoppedAt("INSERT ON payments") { app.invoiceRepository.finalize(id) }
        assertEquals(InvoiceStatus.DRAFT, dao.getById(id)!!.status)
        assertNull(dao.getById(id)!!.invoiceNumber)
        app.invoiceRepository.finalize(id)
        assertEquals("no gap in the numbers", expected, dao.getById(id)!!.invoiceNumber)
        assertEquals(1, app.database.paymentDao().getForInvoice(id).size)
    }
}

/** Storno: the Stornorechnung and the mark on the original belong together. */
@RunWith(AndroidJUnit4::class)
class StopStornoWholeTest {
    @Test fun stoppedStornoLeavesTheInvoiceAsItWas(): Unit = runBlocking {
        GuideSeed.base(app)
        val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
        app.invoiceRepository.finalize(id)
        val before = app.database.invoiceDao().getAll().size
        stoppedAt("UPDATE ON invoices WHEN NEW.id = $id AND NEW.status = 'CANCELLED'") { app.invoiceRepository.cancelWithStornoInvoice(id) }
        assertEquals(before, app.database.invoiceDao().getAll().size)
        assertEquals(InvoiceStatus.FINALIZED, app.database.invoiceDao().getById(id)!!.status)
    }
}

/** Hours split between an order and its project: both parts and the links, or the entry as it was. */
@RunWith(AndroidJUnit4::class)
class StopOrderCoverWholeTest {
    @Test fun stoppedSplitLeavesTheHoursAsTheyWere(): Unit = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage",
            quantity = 8.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)))
        val project = Zeiten.projectFromOrder(app, order)
        app.orderRepository.markStages(order, bestaetigtAt = day)
        val dao = db.timeEntryDao()
        val first = dao.upsert(TimeEntry(projectId = project, date = day, minutes = 300, hourlyRateNet = 45.0))
        dao.upsert(TimeEntry(projectId = project, date = day.plusDays(1), minutes = 600, hourlyRateNet = 45.0))
        stoppedAt("INSERT ON time_entries") { Zeiten.applyOrderCover(app, project) }
        assertEquals(listOf(300, 600), dao.forProject(project).map { it.minutes })
        assertNull("the link is undone too", dao.getById(first)!!.invoiceId)
        Zeiten.applyOrderCover(app, project)
        val (covered, open) = dao.forProject(project).partition { it.isBilled }
        assertEquals(listOf(300, 180), covered.map { it.minutes })
        assertEquals(listOf(420), open.map { it.minutes })
    }
}

/** An old invoice taken over as paid: invoice, payment and file, or nothing. */
@RunWith(AndroidJUnit4::class)
class StopImportedInvoiceWholeTest {
    @Test fun stoppedImportLeavesNothingAndTheRepeatMakesOne(): Unit = runBlocking {
        GuideSeed.base(app)
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val scan = Uri.fromFile(File(app.cacheDir, "TEST.pdf").apply { writeText("TEST") })
        suspend fun take(uri: Uri) = ImportedInvoices.create(app, customer, "TEST-7", day, 240.0, 14, ImportedInvoices.PaidState.PAID, 240.0, day, ImportedInvoices.Attachment.Pdf(uri))
        fun files() = File(app.filesDir, "imported_invoices").listFiles().orEmpty().size
        stoppedAt("INSERT ON payments") { take(scan) }
        assertEquals("no invoice without its payment", 0, app.database.invoiceDao().getAll().size)
        assertEquals("and no file left", 0, files())
        assertEquals("TEST stop", runCatching { take(stoppingFile()) }.exceptionOrNull()?.message)
        assertEquals("no invoice without its file", 0, app.database.invoiceDao().getAll().size)

        val invoice = app.database.invoiceDao().getById(take(scan))!!
        assertEquals("Alt TEST-7", invoice.invoiceNumber)
        assertEquals("TEST", File(invoice.attachmentPath!!).readText())
        assertEquals("nothing is open", 0, OpenInvoiceList.load(app).size)
    }
}

/** The same from a list: the repeat takes over what is missing, whole. */
@RunWith(AndroidJUnit4::class)
class StopInvoiceListWholeTest {
    @Test fun theRepeatFinishesTheList(): Unit = runBlocking {
        GuideSeed.base(app)
        val t = Tabelle(listOf("Rechnungsnummer", "Datum", "Kunde", "Betrag (brutto)", "Bezahlt"),
            listOf(listOf("TEST-1", "02.12.2026", "TEST Alt", "100,00", "100,00"), listOf("TEST-2", "03.12.2026", "TEST Neu", "50,00", "50,00")))
        suspend fun preview() = TabellenImport.preview(app, TabellenImport.Art.RECHNUNGEN, t, TabellenImport.guess(TabellenImport.Art.RECHNUNGEN, t.header))
        val customers = app.database.customerDao().getAll().size
        stoppedAt("INSERT ON payments WHEN NEW.amount = 50") { TabellenImport.apply(app, preview(), emptySet()) }
        assertEquals("the first line is there, the second not at all", listOf("Alt TEST-1"), app.database.invoiceDao().getAll().map { it.invoiceNumber })
        assertEquals("not even its new customer", customers + 1, app.database.customerDao().getAll().size)
        assertEquals(1, TabellenImport.apply(app, preview(), emptySet()).created)
        assertEquals(listOf("Alt TEST-1", "Alt TEST-2"), app.database.invoiceDao().getAll().map { it.invoiceNumber }.sortedBy { it })
        assertEquals("both are paid", 0, OpenInvoiceList.load(app).size)
    }
}

/** „Erledigt“ in the Termine app: order delivered, date for the invoice, appointment done – all of it or nothing. */
@RunWith(AndroidJUnit4::class)
class StopAppointmentDoneWholeTest {
    @Test fun orderInvoiceDateAndAppointmentTogether(): Unit = runBlocking {
        GuideSeed.base(app)
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Holz",
            quantity = 2.0, unit = "Ster", unitPriceNet = 80.0, taxRateType = TaxRateType.REDUCED)))
        app.orderRepository.markStages(order, bestaetigtAt = LocalDate.of(2026, 11, 20))
        val invoice = app.database.orderDao().getById(order)!!.invoiceId!!
        val before = app.database.invoiceDao().getById(invoice)!!.performanceDate
        val t = C.answer(C.json(KontorTermineHandlers.call(app, C.SAVE, C.terminJson(C.Termin(title = "TEST Liefern", date = "$day", customerId = customer, orderId = order)))), C::termin).value!!
        fun done() = C.answer(C.json(KontorTermineHandlers.call(app, C.DONE, C.doneJson(C.Done(t.id, true, "$day", orderDelivered = true, takeDateForInvoice = true)))), C::termin)
        sql.execSQL("CREATE TRIGGER test_stop BEFORE UPDATE ON invoices BEGIN SELECT RAISE(ABORT, 'TEST stop'); END")
        assertFalse(done().ok)
        sql.execSQL("DROP TRIGGER test_stop")
        assertEquals("the order is not delivered yet", null, app.database.orderDao().getById(order)!!.geliefertAt)
        assertEquals("its draft is untouched", before, app.database.invoiceDao().getById(invoice)!!.performanceDate)
        assertEquals("GEPLANT", app.database.appointmentDao().getById(t.id)!!.status)
        assertTrue("repeating it puts everything right", done().ok)
        assertEquals(day, app.database.invoiceDao().getById(invoice)!!.performanceDate)
        assertEquals(day, app.database.orderDao().getById(order)!!.geliefertAt)
        assertEquals("ERLEDIGT", app.database.appointmentDao().getById(t.id)!!.status)
    }
}

/** A price table gets another VAT rate: the table and all its entries, or nothing. */
@RunWith(AndroidJUnit4::class)
class StopPriceTableWholeTest {
    @Test fun tableAndEntriesHaveTheSameVatRate(): Unit = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        val unit = db.unitDao().findByLabel("Stück")!!.id
        val kind = PriceTables.newCategory(db, "TEST Sorte")
        listOf("A", "B", "C").forEachIndexed { i, l -> db.attributeOptionDao().upsert(AttributeOption(categoryId = kind.id, label = l, sortOrder = i)) }
        val table = PriceTables.create(db, "TEST Tabelle", unit, TaxRateType.REDUCED, listOf(kind.id))
        val second = db.productDao().observeAll().first()[1].id
        stoppedAt("UPDATE ON products WHEN NEW.id = $second") { PriceTables.update(db, table, table.name, unit, TaxRateType.STANDARD) }
        assertEquals("the table still says 7 %", TaxRateType.REDUCED, db.priceMatrixGroupDao().getAll().single().defaultTaxRate)
        assertEquals("and so do all its entries", 3, db.productDao().getAll().count { it.defaultTaxRate == TaxRateType.REDUCED })
        PriceTables.update(db, db.priceMatrixGroupDao().getAll().single(), table.name, unit, TaxRateType.STANDARD)
        assertEquals("the repeat changes all", 3, db.productDao().getAll().count { it.defaultTaxRate == TaxRateType.STANDARD })
        assertEquals(TaxRateType.STANDARD, db.priceMatrixGroupDao().getAll().single().defaultTaxRate)
    }
}

/** A new table and a deleted one: with all entries, or not at all. */
@RunWith(AndroidJUnit4::class)
class StopPriceTableNewAndDeletedWholeTest {
    @Test fun allEntriesOrNone(): Unit = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        val unit = db.unitDao().findByLabel("Stück")!!.id
        val kind = PriceTables.newCategory(db, "TEST Sorte")
        listOf("A", "B", "C").forEachIndexed { i, l -> db.attributeOptionDao().upsert(AttributeOption(categoryId = kind.id, label = l, sortOrder = i)) }
        suspend fun create() = PriceTables.create(db, "TEST Tabelle", unit, TaxRateType.REDUCED, listOf(kind.id))
        stoppedAt("INSERT ON products WHEN (SELECT COUNT(*) FROM products) = 1") { create() }
        assertEquals("no table", 0, db.priceMatrixGroupDao().getAll().size)
        assertEquals("no entries", 0, db.productDao().getAll().size)
        val table = create()
        assertEquals(3, db.productDao().getAll().size)
        stoppedAt("DELETE ON products WHEN (SELECT COUNT(*) FROM products) = 2") { PriceTables.delete(db, table) }
        assertEquals("the table is still complete", 3, db.productDao().getAll().size)
        assertEquals(1, db.priceMatrixGroupDao().getAll().size)
        PriceTables.delete(db, table)
        assertEquals(0, db.productDao().getAll().size + db.priceMatrixGroupDao().getAll().size)
    }
}

// -------------------------------------------------------------------------------------------------- stock

/** Goods received: every line and the status, or nothing. */
@RunWith(AndroidJUnit4::class)
class StopGoodsReceivedWholeTest {
    @Test fun stoppedReceiptBooksNoLine(): Unit = runBlocking {
        val db = app.database
        val supplier = db.customerDao().upsert(Customer(name = "TEST Handel", customerNumber = "70001", contactRole = ContactRole.LIEFERANT))
        fun line(text: String) = PurchaseOrderLine(orderId = 0, position = 0, description = text, quantity = 4.0, unit = "Stück", unitPriceNet = 1.0)
        val order = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = supplier, orderDate = day), listOf(line("TEST a"), line("TEST b")))
        val ids = db.einkaufDao().lines(order.id).map { it.id }
        stoppedAt("UPDATE ON purchase_order_lines WHEN NEW.id = ${ids[1]}") { Einkauf.receive(db, order.id, ids.associateWith { 4.0 }) }
        assertEquals(listOf(0.0, 0.0), db.einkaufDao().lines(order.id).map { it.receivedQuantity })
        assertEquals(PurchaseOrderStatus.BESTELLT, db.einkaufDao().order(order.id)!!.status)
    }
}

// ------------------------------------------------------------------------------------------------- restore

/** A cut-off restore gets the old files back at the next start. If that start is cut off too, the one after it deletes what was back. */
@RunWith(AndroidJUnit4::class)
class StopPutBackGapTest {
    @Test fun filesAlreadyPutBackAreDeletedByTheNextStart(): Unit = runBlocking {
        app.database.openHelper.writableDatabase
        // As a restore leaves it after placing the backup's files, before the database is exchanged; then one start got „a“ back and ended.
        val work = File(app.filesDir, BackupService.STAGING_DIR + "/TEST")
        val b = File(work, "old/TEST_b/b.jpg").apply { parentFile!!.mkdirs(); writeText("b") }
        File(work, "placing").createNewFile()
        val a = File(app.filesDir, "TEST_a/a.jpg").apply { parentFile!!.mkdirs(); writeText("a") }
        val waiting = File(app.getDatabasePath(BackupService.DB_NAME).path + ".restore").apply { writeText("TEST") }
        BackupService.clearStaging(app)
        assertTrue("the rest comes back", File(app.filesDir, "TEST_b/b.jpg").isFile)
        assertFalse("GAP: what the first start had put back is gone", a.exists())
        assertFalse(b.exists()); assertFalse(work.exists()); assertFalse(waiting.exists())
    }
}

// ------------------------------------------------------------------------------------------------- receipts

/** A receipt with two VAT rates: the receipt is stored first, its split after. */
@RunWith(AndroidJUnit4::class)
class StopReceiptSplitWholeTest {
    @Test fun receiptAndSplitTogetherOrNotAtAll(): Unit = runBlocking {
        val db = app.database
        val receipt = Expense(date = day, supplier = "TEST Baumarkt", gross = 50.70, inputTaxDeductible = true)
        fun split(a: Double, b: Double) = listOf(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = a, category = "TOOLS"),
            ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = b, category = "MATERIAL"))
        stoppedAt("INSERT ON expense_lines") { Belege.saveExpense(app, receipt, null, lines = split(40.0, 10.70)) }
        assertEquals("no receipt without its split", 0, db.expenseDao().getAll().size)

        val id = Belege.saveExpense(app, receipt, null, lines = split(40.0, 10.70))
        assertEquals("the repeat makes one receipt", 1, db.expenseDao().getAll().size)
        stoppedAt("INSERT ON expense_lines") { Belege.saveExpense(app, db.expenseDao().getById(id)!!.copy(note = "TEST neu"), null, lines = split(30.0, 20.70)) }
        assertEquals("the old split stays", listOf(40.0, 10.70), db.expenseLineDao().forExpense(id).map { it.gross })
        assertEquals("and so does the receipt", "", db.expenseDao().getById(id)!!.note)

        // At the tax advisor already: the correction is not logged without the change.
        db.expenseDao().markExported(listOf(id), 1L)
        stoppedAt("UPDATE ON expenses") { Belege.saveExpense(app, db.expenseDao().getById(id)!!.copy(supplier = "TEST Markt"), null, "TEST Tippfehler") }
        assertEquals(0, db.expenseDao().corrections(id).size)
        Belege.saveExpense(app, db.expenseDao().getById(id)!!.copy(supplier = "TEST Markt"), null, "TEST Tippfehler")
        assertEquals("logged once", 1, db.expenseDao().corrections(id).size)
        assertEquals("TEST Markt", db.expenseDao().getById(id)!!.supplier)
    }
}

/** A new receipt with its photo: the photo is stored first, then the receipt that names it. */
@RunWith(AndroidJUnit4::class)
class StopReceiptPhotoWholeTest {
    @Test fun noReceiptWithoutItsPhotoAndNoPhotoLeft(): Unit = runBlocking {
        val db = app.database
        val receipt = Expense(date = day, supplier = "TEST Tankstelle", gross = 60.0)
        suspend fun save(uri: Uri, e: Expense = receipt) = Belege.saveExpense(app, e, Belege.Attachment.FileUri(uri, "pdf"))
        fun files() = Belege.dir(app).listFiles()!!.map { it.name }
        assertEquals("TEST stop", runCatching { save(stoppingFile()) }.exceptionOrNull()?.message)
        assertEquals("no receipt without its photo", 0, db.expenseDao().getAll().size)
        val good = Uri.fromFile(File(app.cacheDir, "TEST.pdf").apply { writeText("TEST") })
        stoppedAt("INSERT ON expenses") { save(good) }
        assertEquals("a photo without a receipt is tidied up", emptyList<String>(), files())

        val id = save(good)
        val first = db.expenseDao().getAll().single()
        assertEquals("TEST", Belege.file(app, first.fileName!!).readText())
        // A new photo refused: the old one is still named and still there.
        Thread.sleep(5) // file names carry the time
        stoppedAt("UPDATE ON expenses") { save(good, first) }
        assertEquals(first, db.expenseDao().getById(id))
        assertEquals(listOf(first.fileName), files())
        Thread.sleep(5)
        save(good, first)
        assertEquals("the new photo takes the place of the old one", listOf(db.expenseDao().getById(id)!!.fileName), files())
        assertTrue(first.fileName !in files())
    }
}

/** A bank statement gets a new file: the old one is deleted before the row names the new one. */
@RunWith(AndroidJUnit4::class)
class StopStatementFileGapTest {
    @Test fun theStatementNamesAFileThatIsGone(): Unit = runBlocking {
        val good = Uri.fromFile(File(app.cacheDir, "TEST.pdf").apply { writeText("TEST") })
        val id = Belege.saveStatement(app, BankStatement(year = 2026, month = 11, fileName = ""), Belege.Attachment.FileUri(good, "pdf"))
        val old = app.database.bankStatementDao().getById(id)!!
        assertTrue(Belege.file(app, old.fileName).isFile)
        Thread.sleep(5) // file names carry the time
        stoppedAt("UPDATE ON bank_statements") { Belege.saveStatement(app, old, Belege.Attachment.FileUri(good, "pdf")) }
        assertEquals(old.fileName, app.database.bankStatementDao().getById(id)!!.fileName)
        assertFalse("GAP: the old file is gone", Belege.file(app, old.fileName).exists())
    }
}

/** Deleting: the file goes first, the row after. Stopped in between, the scan is lost and the row stays; deleting again works. */
@RunWith(AndroidJUnit4::class)
class StopDeleteGapTest {
    @Test fun importedInvoiceAndReceiptLoseTheirFile(): Unit = runBlocking {
        GuideSeed.base(app)
        val good = Uri.fromFile(File(app.cacheDir, "TEST.pdf").apply { writeText("TEST") })
        val id = ImportedInvoices.create(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA), "TEST-7", day, 240.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, day, ImportedInvoices.Attachment.Pdf(good))
        val invoice = app.database.invoiceDao().getById(id)!!
        stoppedAt("DELETE ON invoices") { ImportedInvoices.delete(app, invoice) }
        assertNotNull(app.database.invoiceDao().getById(id))
        assertFalse("GAP: the invoice is there, its scan is not", File(invoice.attachmentPath!!).exists())
        ImportedInvoices.delete(app, invoice)
        assertNull(app.database.invoiceDao().getById(id))

        val receipt = Belege.saveExpense(app, Expense(date = day, supplier = "TEST Markt", gross = 5.0), Belege.Attachment.FileUri(good, "pdf"))
        val photo = app.database.expenseDao().getById(receipt)!!.fileName!!
        stoppedAt("DELETE ON expenses") { Belege.deleteExpense(app, receipt) }
        assertNotNull(app.database.expenseDao().getById(receipt))
        assertFalse("GAP: the receipt is there, its photo is not", Belege.file(app, photo).exists())
    }
}

// ---------------------------------------------------------------------------------------------- first start

/** The units and forms every install starts with: a start that was cut off is done again at the next one, and nothing comes twice. */
@RunWith(AndroidJUnit4::class)
class StopFirstStartWholeTest {
    @Test fun theNextStartFinishesTheFirst(): Unit = runBlocking {
        val db = app.database
        val settings = app.settingsRepository
        // The app under test may have started once already; begin like a new install.
        listOf("templateNames061", "overlayNoYearSeeded", "formTemplatesSeeded", UnitSeeds.FLAG_731).forEach { settings.clearFlag(it) }
        stoppedAt("INSERT ON units WHEN NEW.label = 'Tag'") { UnitSeeds.ensureSeeded(db) }
        assertEquals("all units or none", 0, db.unitDao().count())
        UnitSeeds.ensureSeeded(db)
        assertNotNull(db.unitDao().findByLabel("Tag"))
        val units = db.unitDao().count()
        UnitSeeds.ensureSeeded(db)
        assertEquals(units, db.unitDao().count())

        // Units that came later: a unit deleted afterwards stays deleted.
        sql.execSQL("DELETE FROM units WHERE label = 'Einsatz'")
        stoppedAt("INSERT ON units WHEN NEW.label = 'Einsatz'") { UnitSeeds.addNewDefaults(db, settings) }
        UnitSeeds.addNewDefaults(db, settings)
        assertNotNull("added by the next start", db.unitDao().findByLabel("Einsatz"))
        sql.execSQL("DELETE FROM units WHERE label = 'Einsatz'")
        UnitSeeds.addNewDefaults(db, settings)
        assertNull("deleted stays deleted", db.unitDao().findByLabel("Einsatz"))

        suspend fun names() = db.invoiceTemplateDao().observeAll().first().map { it.name }.sorted()
        val all = listOf(DefaultTemplates.FORM_NAME, DefaultTemplates.OVERLAY_NAME, DefaultTemplates.OVERLAY_NO_YEAR_NAME).sorted()
        stoppedAt("INSERT ON invoice_templates WHEN NEW.mode = 'FORM_LAYOUT'") { DefaultTemplates.ensure(app) }
        DefaultTemplates.ensure(app)
        assertEquals("all three forms, each once", all, names())
        assertEquals(DefaultTemplates.FORM_NAME, db.invoiceTemplateDao().getDefault()?.name)

        // Stopped after the forms were stored and before the marks were set: no second copy.
        listOf("overlayNoYearSeeded", "formTemplatesSeeded").forEach { settings.clearFlag(it) }
        DefaultTemplates.ensure(app)
        assertEquals(all, names())
        // A form the user deletes stays deleted.
        db.invoiceTemplateDao().observeAll().first().first { it.name == DefaultTemplates.OVERLAY_NAME }.let { db.invoiceTemplateDao().delete(it) }
        DefaultTemplates.ensure(app)
        assertEquals(all - DefaultTemplates.OVERLAY_NAME, names())
    }
}

/** Practice data: customers, draft invoice and draft offer, or nothing. */
@RunWith(AndroidJUnit4::class)
class StopPracticeDataWholeTest {
    @Test fun stoppedPracticeDataLeavesNothingAndTheRepeatBringsAll(): Unit = runBlocking {
        val db = app.database
        GuideSeed.base(app)
        val answers = PaketInstaller.withDefaults(PaketKatalog.HANDWERK, mapOf(PaketKatalog.KU to "nein", "gewerk" to "maler"))
        val customers = db.customerDao().getAll().size
        for (second in listOf("offers", "invoices")) {
            stoppedAt("INSERT ON $second") { PaketInstaller.loadPractice(app, PaketKatalog.HANDWERK, answers) }
            assertEquals("no customers without their cases", customers, db.customerDao().getAll().size)
            assertEquals(0, db.offerDao().getAll().size)
            assertEquals(0, db.invoiceDao().getAll().size)
        }
        assertEquals(PaketInstaller.Uebung(3, 1, 1), PaketInstaller.loadPractice(app, PaketKatalog.HANDWERK, answers))
        assertEquals("a second press adds nothing", PaketInstaller.Uebung(0, 0, 0), PaketInstaller.loadPractice(app, PaketKatalog.HANDWERK, answers))
    }
}
