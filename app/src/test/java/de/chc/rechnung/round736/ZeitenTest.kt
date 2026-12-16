/* 736: module "Zeiten & Projekte" – rules, the way through the other modules, the database update. TEST data only. */
package de.chc.rechnung.round736

import android.database.sqlite.SQLiteConstraintException
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.zeiten.MIGRATION_33_34
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Pure rules: reading times and durations, invoice lines, offered vs. recorded hours. */
class ZeitenRulesTest {
    @Test fun clock() {
        assertEquals(450, Zeiten.parseClock("7:30"))
        assertEquals(450, Zeiten.parseClock("7.30"))
        assertEquals(450, Zeiten.parseClock("0730"))
        assertEquals(450, Zeiten.parseClock("730"))
        assertEquals(420, Zeiten.parseClock("7"))
        assertEquals(1020, Zeiten.parseClock("17"))
        assertEquals(1440, Zeiten.parseClock("24:00"))
        assertNull(Zeiten.parseClock("25"))
        assertNull(Zeiten.parseClock("7:61"))
        assertNull(Zeiten.parseClock("abc"))
        assertNull(Zeiten.parseClock(""))
    }

    @Test fun duration() {
        assertEquals(150, Zeiten.parseDuration("2,5"))
        assertEquals(150, Zeiten.parseDuration("2.5"))
        assertEquals(150, Zeiten.parseDuration("2:30"))
        assertEquals(20, Zeiten.parseDuration("0:20"))
        assertEquals(480, Zeiten.parseDuration("8"))
        assertNull(Zeiten.parseDuration("0"))
        assertNull(Zeiten.parseDuration("2:75"))
        assertNull(Zeiten.parseDuration("25"))
    }

    @Test fun worked() {
        assertEquals(480, Zeiten.workedMinutes(450, 960, 30))
        assertNull("end before start", Zeiten.workedMinutes(960, 450, 0))
        assertNull("break too long", Zeiten.workedMinutes(450, 480, 30))
        assertEquals(1.33, Zeiten.hours(80), 0.0)
        assertEquals("1,33 Std.", Zeiten.hoursLabel(80))
        assertEquals("8 Std.", Zeiten.hoursLabel(480))
    }

    @Test fun hourUnits() {
        listOf("Stunde", "stunden", "Std.", "h").forEach { assertTrue(it, Zeiten.isHourUnit(it)) }
        listOf("Tag", "Stück", "pauschal", "Monat").forEach { assertTrue(it, !Zeiten.isHourUnit(it)) }
    }

    private val project = Project(id = 1, name = "TEST Badsanierung")
    private fun e(id: Long, day: Int, minutes: Int, activity: String, rate: Double, worker: String = "", product: Long? = null) = TimeEntry(
        id = id, projectId = 1, date = LocalDate.of(2026, 12, day), minutes = minutes, activity = activity, hourlyRateNet = rate,
        worker = worker, productId = product, startMinute = 450, endMinute = 450 + minutes
    )

    @Test fun groupedLines() {
        val lines = Zeiten.invoiceLines(project, listOf(
            e(1, 3, 480, "Geselle", 55.0, "TEST Klaus", 7), e(2, 4, 450, "Geselle", 55.0, "TEST Jan", 7), e(3, 5, 120, "Meister", 68.0, product = 8)
        ), Zeiten.InvoiceMode.GROUPED)
        assertEquals(2, lines.size)
        assertEquals("Geselle – TEST Badsanierung (03.–04.12.2026)", lines[0].description)
        assertEquals(15.5, lines[0].quantity, 0.0)
        assertEquals("Stunde", lines[0].unit)
        assertEquals(55.0, lines[0].unitPriceNet, 0.0)
        assertEquals(7L, lines[0].sourceProductId)
        assertEquals("Meister – TEST Badsanierung (05.12.2026)", lines[1].description)
        assertEquals(2.0, lines[1].quantity, 0.0)
    }

    @Test fun groupedSplitsDifferentRates() {
        val lines = Zeiten.invoiceLines(project, listOf(e(1, 3, 60, "Geselle", 55.0), e(2, 4, 60, "Geselle", 60.0)), Zeiten.InvoiceMode.GROUPED)
        assertEquals("a changed rate is its own line", 2, lines.size)
    }

    @Test fun perEntryLines() {
        val lines = Zeiten.invoiceLines(project, listOf(e(2, 4, 90, "Geselle", 55.0, "TEST Jan").copy(description = "Fliesen"), e(1, 3, 60, "Geselle", 55.0, "TEST Klaus")), Zeiten.InvoiceMode.PER_ENTRY)
        assertEquals(2, lines.size)
        assertEquals("03.12.2026 7:30–8:30 · TEST Klaus, Geselle", lines[0].description)
        assertEquals("04.12.2026 7:30–9:00 · TEST Jan, Geselle: Fliesen", lines[1].description)
        assertEquals(1.5, lines[1].quantity, 0.0)
    }

    @Test fun offered() {
        val offerLines = listOf(
            OfferLineItem(offerId = 1, position = 0, description = "Geselle", quantity = 20.0, unit = "Stunde", unitPriceNet = 55.0, taxRateType = TaxRateType.STANDARD, sourceProductId = 7),
            OfferLineItem(offerId = 1, position = 1, description = "Material", quantity = 1.0, unit = "pauschal", unitPriceNet = 300.0, taxRateType = TaxRateType.STANDARD),
            OfferLineItem(offerId = 1, position = 2, description = "Helfer (frei)", quantity = 4.0, unit = "Std.", unitPriceNet = 35.0, taxRateType = TaxRateType.STANDARD),
        )
        val list = Zeiten.offeredHours(offerLines, listOf(
            e(1, 3, 480, "Geselle", 55.0, product = 7), e(2, 3, 60, "Meister", 68.0, product = 8), e(3, 3, 30, "Werkstatt", 0.0, product = 7).copy(billable = false)
        ))
        assertEquals("material is not hours", 2, list.size)
        assertEquals(20.0, list[0].offeredHours, 0.0)
        assertEquals(480, list[0].recordedMinutes)
        assertNull("a typed offer line has no match", list[1].recordedMinutes)
    }

    @Test fun totals() {
        val t = Zeiten.totals(listOf(
            e(1, 3, 90, "Geselle", 55.0), e(2, 3, 60, "Geselle", 55.0).copy(invoiceId = 9), e(3, 3, 30, "Werkstatt", 0.0).copy(billable = false)
        ))
        assertEquals(180, t.minutes)
        assertEquals(90, t.billableOpenMinutes)
        assertEquals(82.5, t.billableOpenNet, 0.0)
        assertEquals(60, t.billedMinutes)
        assertEquals(30, t.internalMinutes)
    }
}

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Seeds a customer, two hourly rates in „Artikel & Leistungen“ and a finished offer with a site address. */
internal object ZeitenSeed {
    data class Seed(val customerId: Long, val geselle: Product, val meister: Product, val offerId: Long)

    suspend fun seed(): Seed {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10736", name = "TEST Familie Bauer", street = "Hauptstraße", houseNumber = "5", postalCode = "67471", city = "Elmstein"))
        // Upsert returns -1 when the customer already exists (the database outlives a single test).
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10736" }.id
        val geselleId = db.productDao().upsert(Product(name = "TEST Geselle", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit"))
        val meisterId = db.productDao().upsert(Product(name = "TEST Meister", unit = "Stunde", defaultUnitPriceNet = 68.0, catalogGroup = "Arbeitszeit"))
        val geselle = db.productDao().getById(geselleId)!!
        val meister = db.productDao().getById(meisterId)!!
        val draft = app.offerRepository.newDraft(customerId).copy(
            deliveryAddressEnabled = true, deliveryName = "Baustelle", deliveryStreet = "Lindenweg", deliveryHouseNumber = "8",
            deliveryPostalCode = "67471", deliveryCity = "Elmstein"
        )
        val offerId = app.offerRepository.saveDraft(draft, listOf(
            OfferLineItem(offerId = 0, position = 0, description = "TEST Geselle", quantity = 20.0, unit = "Stunde", unitPriceNet = 55.0, taxRateType = TaxRateType.STANDARD, sourceProductId = geselle.id),
            OfferLineItem(offerId = 0, position = 1, description = "TEST Meister", quantity = 4.0, unit = "Stunde", unitPriceNet = 68.0, taxRateType = TaxRateType.STANDARD, sourceProductId = meister.id),
            OfferLineItem(offerId = 0, position = 2, description = "Material pauschal", quantity = 1.0, unit = "pauschal", unitPriceNet = 300.0, taxRateType = TaxRateType.STANDARD),
        ))
        app.offerRepository.finalize(offerId)
        return Seed(customerId, geselle, meister, offerId)
    }

    fun entry(projectId: Long, day: Int, start: Int, end: Int, pause: Int, p: Product, billable: Boolean = true) = TimeEntry(
        projectId = projectId, date = LocalDate.of(2026, 12, day), startMinute = start, endMinute = end, breakMinutes = pause,
        minutes = Zeiten.workedMinutes(start, end, pause)!!, productId = p.id, activity = p.name,
        hourlyRateNet = if (billable) p.defaultUnitPriceNet else 0.0, billable = billable
    )
}

/** From the offer to the invoice without typing anything twice; locks and releases. */
@RunWith(AndroidJUnit4::class)
class ZeitenFlowTest {
    @Test fun offerToInvoice() = runBlocking {
        val s = ZeitenSeed.seed()
        val db = app.database

        // 1. Project from the offer: customer, site address and the offer link are taken over.
        val projectId = Zeiten.projectFromOffer(app, s.offerId)
        val project = db.projectDao().getById(projectId)!!
        val offer = db.offerDao().getById(s.offerId)!!
        assertEquals(s.customerId, project.customerId)
        assertEquals(s.offerId, project.offerId)
        assertTrue(project.siteAddressEnabled)
        assertEquals("Lindenweg 8, 67471 Elmstein", project.siteLine)
        assertEquals("Angebot ${offer.offerNumber} – TEST Familie Bauer", project.name)
        assertEquals("a second tap opens the same project", projectId, Zeiten.projectFromOffer(app, s.offerId))

        // 2. The foreman enters one day for three people (one entry each), plus the Meister and internal time.
        val ids = Zeiten.saveEntries(app, ZeitenSeed.entry(projectId, 3, 450, 960, 30, s.geselle), listOf("TEST Klaus", "TEST Jan", "TEST Ole"))
        assertEquals(3, ids.size)
        assertEquals(listOf("TEST Jan", "TEST Klaus", "TEST Ole"), db.timeEntryDao().forProject(projectId).map { it.worker }.sorted())
        Zeiten.saveEntries(app, ZeitenSeed.entry(projectId, 4, 480, 600, 0, s.meister), listOf("TEST Meister Bauer"))
        Zeiten.saveEntries(app, ZeitenSeed.entry(projectId, 4, 600, 660, 0, s.geselle, billable = false).copy(activity = "Werkstatt"), listOf("TEST Klaus"))
        assertEquals("recent names are offered again", "TEST Klaus", db.timeEntryDao().recentWorkers().first())

        // 3. Offered vs. recorded, read from the offer.
        val offered = Zeiten.offeredHours(db.offerDao().getWithLineItems(s.offerId)!!.lineItems, db.timeEntryDao().forProject(projectId))
        assertEquals(2, offered.size)
        assertEquals(20.0, offered[0].offeredHours, 0.0)
        assertEquals("24 h Geselle (3 × 8); the internal hour on the same item does not count", 1440, offered[0].recordedMinutes)
        assertEquals(120, offered[1].recordedMinutes)

        // 4. Invoice: a normal draft for the project's customer, site address as delivery address, service period.
        val invoiceId = Zeiten.createInvoice(app, projectId, Zeiten.InvoiceMode.GROUPED)
        val inv = db.invoiceDao().getWithLineItems(invoiceId)!!
        assertEquals(s.customerId, inv.invoice.customerId)
        assertNull("draft – no number yet", inv.invoice.invoiceNumber)
        assertTrue(inv.invoice.deliveryAddressEnabled)
        assertEquals("Lindenweg", inv.invoice.deliveryStreet)
        assertEquals(LocalDate.of(2026, 12, 3), inv.invoice.performanceDate)
        assertEquals(LocalDate.of(2026, 12, 4), inv.invoice.performanceEndDate)
        val lines = inv.lineItems.sortedBy { it.position }
        assertEquals("internal time is not invoiced", 2, lines.size)
        assertEquals(24.0, lines[0].quantity, 0.0)
        assertEquals(55.0, lines[0].unitPriceNet, 0.0)
        assertEquals(s.geselle.id, lines[0].sourceProductId)
        assertEquals(2.0, lines[1].quantity, 0.0)
        assertEquals(68.0, lines[1].unitPriceNet, 0.0)
        val entries = db.timeEntryDao().forProject(projectId)
        assertTrue(entries.filter { it.billable }.all { it.invoiceId == invoiceId })
        assertTrue(entries.filter { !it.billable }.all { it.invoiceId == null })

        // 5. Billed entries are locked; nothing is billed twice.
        val billed = entries.first { it.billable }
        try { Zeiten.saveEntries(app, billed.copy(minutes = 60), listOf(billed.worker)); fail("billed entry changed") } catch (_: Zeiten.Locked) {}
        try { Zeiten.deleteEntry(app, billed.id); fail("billed entry deleted") } catch (_: Zeiten.Locked) {}
        try { Zeiten.createInvoice(app, projectId, Zeiten.InvoiceMode.GROUPED); fail("billed twice") } catch (_: Zeiten.Locked) {}
        try { Zeiten.deleteProject(app, projectId); fail("project with billed time deleted") } catch (_: Zeiten.Locked) {}

        // 6. Deleting the draft invoice releases the entries again.
        app.invoiceRepository.deleteDraft(inv.invoice)
        assertTrue(db.timeEntryDao().forProject(projectId).all { it.invoiceId == null })

        // 7. The customer cannot be deleted while a project points at them; the project can.
        // (Offers block it too, so the offer goes first – practice-data style – and the project alone must hold.)
        db.offerDao().delete(db.offerDao().getById(s.offerId)!!.copy())
        db.invoiceDao().getAll().filter { it.customerId == s.customerId }.forEach { app.invoiceRepository.deleteDraft(it) }
        try { db.customerDao().delete(db.customerDao().getById(s.customerId)!!); fail("customer with project deleted") }
        catch (_: SQLiteConstraintException) {}
        assertNull("the offer link is cleared, the project stays", db.projectDao().getById(projectId)!!.offerId)
        Zeiten.deleteProject(app, projectId)
        assertNull(db.projectDao().getById(projectId))
        assertTrue("time entries go with their project", db.timeEntryDao().forProject(projectId).isEmpty())
        assertNotNull("the customer stays", db.customerDao().getById(s.customerId))
    }

    @Test fun projectWithoutCustomerIsNotInvoiced() = runBlocking {
        val s = ZeitenSeed.seed()
        val id = Zeiten.saveProject(app, Project(name = "TEST Werkstatt"))
        Zeiten.saveEntries(app, ZeitenSeed.entry(id, 3, 480, 540, 0, s.geselle), listOf("TEST Klaus"))
        try { Zeiten.createInvoice(app, id, Zeiten.InvoiceMode.GROUPED); fail("invoiced without customer") } catch (_: Zeiten.Locked) {}
    }

    @Test fun editKeepsOneEntry() = runBlocking {
        val s = ZeitenSeed.seed()
        val id = Zeiten.saveProject(app, Project(name = "TEST Garten", customerId = s.customerId))
        val entryId = Zeiten.saveEntries(app, ZeitenSeed.entry(id, 3, 480, 540, 0, s.geselle), listOf("TEST Klaus")).single()
        val stored = app.database.timeEntryDao().getById(entryId)!!
        Zeiten.saveEntries(app, stored.copy(minutes = 90), listOf("TEST Jan", "TEST Ole"))
        val after = app.database.timeEntryDao().forProject(id)
        assertEquals("editing never multiplies an entry", 1, after.size)
        assertEquals("TEST Jan", after.single().worker)
        assertEquals(90, after.single().minutes)
    }
}

/** Schema 33 → 34: two new tables, nothing else touched. */
@RunWith(AndroidJUnit4::class)
class ZeitenMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate33To34() {
        helper.createDatabase("z.db", 33).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '1', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10007')")
            close()
        }
        val db = helper.runMigrationsAndValidate("z.db", 34, true, MIGRATION_33_34)
        db.query("SELECT COUNT(*) FROM customers").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.execSQL("INSERT INTO projects (name, customerId, offerId, siteAddressEnabled, siteStreet, siteHouseNumber, sitePostalCode, siteCity, notes, closedAt, createdAt) VALUES ('TEST Projekt', 1, NULL, 0, '', '', '', '', '', NULL, 0)")
        db.execSQL("INSERT INTO time_entries (projectId, date, startMinute, endMinute, breakMinutes, minutes, worker, productId, activity, hourlyRateNet, taxRateType, billable, description, invoiceId, createdAt) VALUES (1, 0, 450, 960, 30, 480, 'TEST Klaus', NULL, 'Geselle', 55.0, 'STANDARD', 1, '', NULL, 0)")
        db.query("SELECT minutes FROM time_entries").use { c -> c.moveToFirst(); assertEquals(480, c.getInt(0)) }
    }
}
