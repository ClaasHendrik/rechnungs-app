/* Sprint 2: P1 Brennholz package – questions, VAT asked not preset (S3), price table, payment terms. TEST data only. */
package de.chc.rechnung.round742

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.FirewoodVat
import de.chc.rechnung.domain.UnitSeeds
import de.chc.rechnung.pakete.PaketInstaller
import de.chc.rechnung.pakete.PaketKatalog
import de.chc.rechnung.pakete.PaketPreistabelle
import de.chc.rechnung.pakete.PaketSuche
import de.chc.rechnung.pakete.has
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

class BrennholzRulesTest {
    private val bh = PaketKatalog.BRENNHOLZ
    private fun answers(vararg a: Pair<String, String>) = PaketInstaller.withDefaults(bh, mapOf(*a))

    @Test fun matcherFindsBrennholz() {
        for (t in listOf("Brennholz", "Kaminholz", "Feuerholz verkaufen", "Brenholz", "Waldbesitzer", "Holzbriketts"))
            assertEquals(t, bh.id, PaketSuche.suggest(t).firstOrNull()?.paket?.id)
        // Craft words still lead to Handwerk & Bau.
        assertEquals(PaketKatalog.HANDWERK.id, PaketSuche.suggest("Holzbau").firstOrNull()?.paket?.id)
        assertEquals(PaketKatalog.HANDWERK.id, PaketSuche.suggest("Tischler").firstOrNull()?.paket?.id)
    }

    @Test fun multiAnswerDefaultAndHas() {
        val a = answers(PaketKatalog.KU to "ja")
        assertEquals("anzuend,dienst", a[PaketKatalog.SORTIMENT])
        assertTrue(a.has(PaketKatalog.SORTIMENT, "dienst"))
        assertFalse(a.has(PaketKatalog.SORTIMENT, "pellets"))
        // Nothing ticked is a valid answer, not a missing one.
        assertTrue(PaketInstaller.missing(bh, answers(PaketKatalog.KU to "ja", PaketKatalog.SORTIMENT to "")).isEmpty())
    }

    @Test fun vatIsAskedOnlyWithoutKleinunternehmer() {
        // S3: Kleinunternehmer are not asked about rates.
        assertTrue(PaketInstaller.missing(bh, answers(PaketKatalog.KU to "ja")).isEmpty())
        assertNull(answers(PaketKatalog.KU to "ja", PaketKatalog.UST_HOLZ to "19")[PaketKatalog.UST_HOLZ])
        // Without § 19 every shown rate question must be answered; there is no default.
        val missing = PaketInstaller.missing(bh, answers(PaketKatalog.KU to "nein")).map { it.id }
        assertEquals(listOf("ust_holz", "ust_lieferung", "ust_dienst"), missing)
        val withPellets = PaketInstaller.missing(bh, answers(PaketKatalog.KU to "nein", PaketKatalog.SORTIMENT to "pellets", "liefern" to "nein")).map { it.id }
        assertEquals(listOf("ust_holz", "ust_brikett"), withPellets)
    }

    @Test fun itemsFollowAnswers() {
        val names = PaketInstaller.items(bh, answers(PaketKatalog.KU to "ja")).map { it.name }
        assertTrue(names.containsAll(listOf("Anzündholz", "Lieferung bis 10 km (frei)", "Lieferung über 50 km", "Sägen vor Ort", "Stapeln beim Kunden")))
        assertFalse(names.any { it.startsWith("Holzbriketts") || it == "Holzpellets" })
        val pickup = PaketInstaller.items(bh, answers(PaketKatalog.KU to "ja", "liefern" to "nein", PaketKatalog.SORTIMENT to "briketts")).map { it.name }
        assertFalse(pickup.any { it.startsWith("Lieferung") })
        assertTrue(pickup.containsAll(listOf("Holzbriketts (Paket)", "Holzbriketts (Palette)")))
        assertFalse("pallet deposit waits for P1-5", pickup.contains("Palettenpfand"))
        assertEquals(names.size, names.distinct().size)
    }

    @Test fun ratesComeFromTheAnswers() {
        val a = answers(PaketKatalog.KU to "nein", PaketKatalog.UST_HOLZ to "19", "ust_lieferung" to "7", "ust_dienst" to "19")
        val items = PaketInstaller.items(bh, a).associateBy { it.name }
        assertEquals(TaxRateType.STANDARD, items.getValue("Anzündholz").taxRate(a))
        assertEquals(TaxRateType.REDUCED, items.getValue("Lieferung bis 25 km").taxRate(a))
        assertEquals(TaxRateType.STANDARD, items.getValue("Sägen vor Ort").taxRate(a))
        assertEquals(TaxRateType.STANDARD, bh.priceTables.single().taxRate(a))
        // Kleinunternehmer: wood keeps 7 % so the F14 card handles a later switch.
        assertEquals(TaxRateType.REDUCED, bh.priceTables.single().taxRate(answers(PaketKatalog.KU to "ja")))
    }

    @Test fun paymentFollowsTheAnswer() {
        val (bar, _, _) = PaketInstaller.planSettings(bh, answers(PaketKatalog.KU to "ja"), BusinessSettings())
        assertEquals(PaymentTerms.CASH_ON_DELIVERY, bar.defaultPaymentTerms)
        val (ueb, _, _) = PaketInstaller.planSettings(bh, answers(PaketKatalog.KU to "ja", "zahlung" to "ueberweisung"), BusinessSettings())
        assertEquals(PaymentTerms.DAYS, ueb.defaultPaymentTerms)
        assertEquals(14, ueb.defaultPaymentTermsDays)
        // A payment term the user chose stays.
        val (own, _, kept) = PaketInstaller.planSettings(bh, answers(PaketKatalog.KU to "ja"), BusinessSettings(defaultPaymentTerms = PaymentTerms.IMMEDIATE))
        assertEquals(PaymentTerms.IMMEDIATE, own.defaultPaymentTerms)
        assertTrue(kept.any { it.title == "Zahlungsbedingung" })
    }

    @Test fun kleinunternehmerLeavesF14CardOn() {
        assertFalse("not asked, so the F14 card may still ask after a switch", PaketInstaller.ratesAsked(bh, answers(PaketKatalog.KU to "ja")))
        assertTrue(PaketInstaller.ratesAsked(bh, answers(PaketKatalog.KU to "nein", PaketKatalog.UST_HOLZ to "7")))
    }

    @Test fun practiceCasesUseOwnTestCustomers() {
        PaketKatalog.ALL.forEach { p ->
            val names = p.practice.customers.map { it.name }
            p.practice.documents.forEach { d ->
                assertTrue("${p.id} ${d.customer}", d.customer in names)
                assertTrue(d.lines.isNotEmpty() && d.lines.all { it.price > 0 && it.quantity > 0 })
            }
            assertEquals(p.id, 1, p.practice.documents.count { it.kind == de.chc.rechnung.pakete.UebungsBeleg.Art.RECHNUNG })
            assertEquals(p.id, 1, p.practice.documents.count { it.kind == de.chc.rechnung.pakete.UebungsBeleg.Art.ANGEBOT })
        }
    }

    @Test fun tableSize() {
        assertEquals(18, bh.priceTables.single().entries)
        assertEquals(6, PaketPreistabelle("x", "Ster", listOf("a" to listOf("1", "2", "3"), "b" to listOf("1", "2"))).entries)
    }
}

@RunWith(AndroidJUnit4::class)
class BrennholzInstallTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Test fun applyCreatesTableAndUnits() = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        ensureTestTemplate(db)
        // The database outlives a single test in this runner: start without price tables.
        db.priceMatrixGroupDao().getAll().forEach { db.priceMatrixGroupDao().delete(it.id) }
        val a = PaketInstaller.withDefaults(PaketKatalog.BRENNHOLZ, mapOf(PaketKatalog.KU to "nein", PaketKatalog.UST_HOLZ to "7", "ust_lieferung" to "7", "ust_dienst" to "19"))
        val plan = PaketInstaller.plan(app, PaketKatalog.BRENNHOLZ, a)
        assertTrue(PaketInstaller.missing(PaketKatalog.BRENNHOLZ, a).isEmpty())
        assertEquals(listOf("Brennholz"), plan.newTables.map { it.name })
        assertTrue(plan.newUnits.containsAll(listOf("Festmeter", "Paket")))
        PaketInstaller.apply(app, plan)

        val table = db.priceMatrixGroupDao().findByName("Brennholz")!!
        assertEquals(TaxRateType.REDUCED, table.defaultTaxRate)
        val ster = db.unitDao().findByLabel("Ster")!!
        val cells = db.productDao().getAll().filter { it.unitId == ster.id && it.defaultTaxRate == TaxRateType.REDUCED && it.defaultUnitPriceNet == 0.0 }
        assertEquals(18, cells.size)
        assertTrue(cells.all { it.defaultUnitPriceNet == 0.0 && it.defaultTaxRate == TaxRateType.REDUCED })
        assertEquals("VOLUME", db.unitDao().findByLabel("Festmeter")!!.type.name)
        assertEquals(TaxRateType.STANDARD, db.productDao().getAll().single { it.name == "Sägen vor Ort" }.defaultTaxRate)
        // The rate was chosen here, so the old F14 card does not ask again.
        assertTrue(app.settingsRepository.isMarked(FirewoodVat.FLAG))
        assertEquals(PaymentTerms.CASH_ON_DELIVERY, app.settingsRepository.settingsFlow.first().defaultPaymentTerms)

        // P1-TC1 as the practice invoice (draft, no number): 2 × 90 + 25 + 6 = 211,00 net, all at the chosen 7 %.
        assertEquals(PaketInstaller.Uebung(3, 1, 1), PaketInstaller.loadPractice(app, PaketKatalog.BRENNHOLZ, a))
        val maria = db.customerDao().getAll().single { it.name == "TEST Maria Beispiel" }
        val inv = db.invoiceDao().getAllForCustomer(maria.id).single()
        assertNull(inv.invoiceNumber)
        assertEquals(PaymentTerms.CASH_ON_DELIVERY, inv.paymentTerms)
        val lines = db.invoiceLineItemDao().getForInvoice(inv.id)
        assertEquals(211.0, lines.sumOf { it.quantity * it.unitPriceNet }, 0.001)
        assertTrue(lines.all { it.taxRateType == TaxRateType.REDUCED })
        assertTrue("linked to the table entry", lines.first().sourceProductId != null)
        // No briquettes sold: the offer has no briquette line.
        val gasthof = db.customerDao().getAll().single { it.name == "TEST Gasthof Zur Linde GmbH" }
        val offerLines = db.offerLineItemDao().getForOffer(db.offerDao().getAll().single { it.customerId == gasthof.id }.id)
        assertEquals(listOf("Brennholz Buche, kammergetrocknet", "Lieferung bis 50 km"), offerLines.map { it.description })

        // Applying again: the existing table is kept, nothing is duplicated.
        val count = db.productDao().getAll().size
        val again = PaketInstaller.plan(app, PaketKatalog.BRENNHOLZ, a)
        assertTrue(again.newTables.isEmpty())
        assertTrue(again.kept.any { it.title == "Preistabelle „Brennholz“" })
        PaketInstaller.apply(app, again, now = System.currentTimeMillis() + 1000)
        assertEquals(count, db.productDao().getAll().size)
        assertEquals(1, db.priceMatrixGroupDao().getAll().size)
    }
}

/** A plain default Vordruck, as every installed app has one (invoices need a template). */
internal suspend fun ensureTestTemplate(db: de.chc.rechnung.data.AppDatabase) {
    if (db.invoiceTemplateDao().getDefault() != null) return
    db.invoiceTemplateDao().upsert(de.chc.rechnung.data.InvoiceTemplate(
        name = "TEST Vordruck", mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT,
        fieldPositionsJson = de.chc.rechnung.data.TemplateJson.encodeFieldPositions(de.chc.rechnung.data.TemplateJson.defaultOverlayFieldPositions()),
        lineItemColumnsJson = de.chc.rechnung.data.TemplateJson.encodeColumns(de.chc.rechnung.data.TemplateJson.defaultColumns()),
        isDefault = true))
}
