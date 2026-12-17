/* 742, stream B: industry packages – matcher (C22), installer rules, schema 36. TEST data only. */
package de.chc.rechnung.round742

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.UnitSeeds
import de.chc.rechnung.pakete.MIGRATION_35_36
import de.chc.rechnung.pakete.PaketInstaller
import de.chc.rechnung.pakete.PaketKatalog
import de.chc.rechnung.pakete.PaketSuche
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

class PaketSucheTest {
    private fun first(text: String) = PaketSuche.suggest(text).firstOrNull()?.paket?.id

    @Test fun tradesFindHandwerk() {
        for (t in listOf("Malermeister", "Elektriker", "ich mache Elektrik", "Fliesn", "Sanitär und Heizung", "sanitaer", "Schreinerei", "Gas Wasser Installateur", "Trockenbau"))
            assertEquals(t, PaketKatalog.HANDWERK.id, first(t))
    }

    @Test fun neutralWords() {
        assertEquals(PaketKatalog.NEUTRAL.id, first("Freiberufler"))
        for (t in listOf("Dachdeckerei", "Zimmerei", "Maurer", "Rohbau")) assertEquals(t, PaketKatalog.HANDWERK.id, first(t))
        assertEquals(PaketKatalog.NEUTRAL.id, first("Kleingewerbe Dienstleistung"))
    }

    @Test fun nothingForUnknownOrEmpty() {
        assertTrue(PaketSuche.suggest("").isEmpty())
        assertTrue(PaketSuche.suggest("   ").isEmpty())
        assertTrue(PaketSuche.suggest("Friseur").isEmpty())
        assertTrue("short words are not matched by typo", PaketSuche.suggest("Bad").isEmpty())
    }

    @Test fun atMostThreeBestFirst() {
        val hits = PaketSuche.suggest("Handwerk Dienstleistung")
        assertTrue(hits.size in 1..3)
        assertEquals(hits.sortedByDescending { it.score }, hits)
    }

    @Test fun keywordsAreLowerCaseAndPracticeCustomersAreTest() {
        PaketKatalog.ALL.forEach { p ->
            p.keywords.forEach { assertEquals(it, it.lowercase()) }
            p.practice.customers.forEach { assertTrue(it.name, it.name.startsWith("TEST")) }
        }
        // Every check referenced by content exists in the verification record.
        PaketKatalog.ALL.forEach { p -> (p.items.mapNotNull { it.needsCheck } + p.texts.mapNotNull { it.needsCheck }).forEach { id -> assertTrue("${p.id} $id", p.check(id) != null) } }
    }
}

class PaketRulesTest {
    private val hw = PaketKatalog.HANDWERK

    @Test fun kuMustBeAnswered() {
        val a = PaketInstaller.withDefaults(hw, emptyMap())
        assertEquals(listOf(PaketKatalog.KU), PaketInstaller.missing(hw, a).map { it.id })
        assertNull("§ 13b question only without Kleinunternehmer", a["sub13b"])
        val b = PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "nein"))
        assertTrue(PaketInstaller.missing(hw, b).isEmpty())
        assertEquals("nein", b["sub13b"])
        // Answer to a hidden question is dropped.
        assertNull(PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "ja", "sub13b" to "ja"))["sub13b"])
    }

    @Test fun itemsFollowAnswersAndChecks() {
        val elektro = PaketInstaller.items(hw, PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "nein", "gewerk" to "elektro")))
        assertTrue(elektro.any { it.name == "Steckdose setzen" })
        assertFalse("Photovoltaik waits for the expert check (P2-7)", elektro.any { it.name == "Photovoltaik-Anlage" })
        assertFalse(elektro.any { it.name == "Wand streichen" })
        val zonen = PaketInstaller.items(hw, PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "nein", "anfahrt" to "zonen")))
        assertEquals(3, zonen.count { it.name.startsWith("Anfahrt Zone") })
        // Priority-one trades (Claas 17.12.): each of the four gets its own items, none of another trade's.
        val trades = listOf("elektro" to "Elektroinstallation", "shk" to "Sanitär & Heizung", "maler" to "Malerarbeiten", "tischler" to "Tischlerarbeiten",
            "maurer" to "Maurer- und Betonarbeiten", "zimmerer" to "Zimmerarbeiten", "dachdecker" to "Dacharbeiten")
        for ((g, group) in trades) {
            val list = PaketInstaller.items(hw, PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "nein", "gewerk" to g)))
            assertTrue(g, list.count { it.group == group } >= 5)
            assertEquals(g, 1, list.map { it.group }.filter { it in trades.map { t -> t.second } }.distinct().size)
        }
        assertFalse(zonen.any { it.name == "Anfahrtspauschale" })
    }

    @Test fun textsOnlyReplaceDefaults() {
        val a = PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "nein", "form" to "ich"))
        val (s, changes, kept) = PaketInstaller.planSettings(hw, a, BusinessSettings(closingText = "TEST Mein eigener Schlusstext"))
        assertEquals("Für die ausgeführten Arbeiten erlaube ich mir zu berechnen:", s.introText)
        assertEquals("TEST Mein eigener Schlusstext", s.closingText)
        assertTrue(kept.any { it.title == "Schlusstext Rechnung" })
        assertFalse("KU off", s.isKleinunternehmer)
        assertTrue(s.advanceInvoices)
        assertTrue(changes.any { it.title == "Kleinunternehmer" })
        // Notes that wait for the experts are never written into the settings.
        assertFalse(s.closingText.contains("13b") || s.introText.contains("35a"))
    }

    @Test fun ownSettingsStay() {
        val a = PaketInstaller.withDefaults(hw, mapOf(PaketKatalog.KU to "ja"))
        val (s, _, kept) = PaketInstaller.planSettings(hw, a, BusinessSettings(defaultPaymentTermsDays = 30, offerValidityDays = 60))
        assertEquals(30, s.defaultPaymentTermsDays)
        assertEquals(60, s.offerValidityDays)
        assertEquals(2, kept.count { it.title == "Zahlungsziel" || it.title == "Angebote gültig" })
    }

    @Test fun answersRoundTrip() {
        val a = mapOf("ku" to "nein", "gewerk" to "maler")
        assertEquals(a, PaketInstaller.decodeAnswers(PaketInstaller.encodeAnswers(a)))
    }
}

@RunWith(AndroidJUnit4::class)
class PaketInstallTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Test fun applyHandwerkThenNeutral() = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        app.settingsRepository.save(BusinessSettings(businessName = "TEST Malerbetrieb", offerIntroText = "TEST Eigener Angebotstext"))
        db.productDao().upsert(Product(name = "Wand streichen", unit = "m²", defaultUnitPriceNet = 8.0))

        val plan = PaketInstaller.plan(app, PaketKatalog.HANDWERK, mapOf(PaketKatalog.KU to "nein", "gewerk" to "maler"))
        assertFalse("existing product is not duplicated", plan.newItems.any { it.name == "Wand streichen" })
        assertTrue(plan.newItems.any { it.name == "Decke streichen" })
        assertTrue(plan.waitingForCheck.isNotEmpty())
        PaketInstaller.apply(app, plan)

        val products = db.productDao().getAll()
        assertEquals(8.0, products.single { it.name == "Wand streichen" }.defaultUnitPriceNet, 0.0)
        val decke = products.single { it.name == "Decke streichen" }
        assertEquals(0.0, decke.defaultUnitPriceNet, 0.0)
        assertEquals("Malerarbeiten", decke.catalogGroup)
        assertEquals("m²", decke.unit)
        assertTrue(decke.unitId != 0L)
        val s = app.settingsRepository.settingsFlow.first()
        assertEquals("TEST Malerbetrieb", s.businessName)
        assertEquals("TEST Eigener Angebotstext", s.offerIntroText)
        assertEquals("Für die ausgeführten Arbeiten erlauben wir uns zu berechnen:", s.introText)
        assertFalse(s.isKleinunternehmer)
        assertTrue(s.advanceInvoices)
        assertEquals(PaketKatalog.HANDWERK.id, PaketInstaller.currentPackage(app)?.id)
        val row = db.paketInstallationDao().current()!!
        assertEquals("maler", PaketInstaller.decodeAnswers(row.answers)["gewerk"])
        assertEquals("", row.rechtsstand)

        // Practice customers: TEST only, added once.
        ensureTestTemplate(db)
        val hwAnswers = PaketInstaller.withDefaults(PaketKatalog.HANDWERK, mapOf(PaketKatalog.KU to "nein", "gewerk" to "maler"))
        assertEquals(PaketInstaller.Uebung(3, 1, 1), PaketInstaller.loadPractice(app, PaketKatalog.HANDWERK, hwAnswers))
        assertEquals("a second press adds nothing", PaketInstaller.Uebung(0, 0, 0), PaketInstaller.loadPractice(app, PaketKatalog.HANDWERK, hwAnswers))
        assertTrue(db.customerDao().getAll().all { it.name.startsWith("TEST") })
        // P2-TC1 as the practice offer: netto 761,00, all at 19 % → USt. 144,59, brutto 905,59; linked to the catalogue.
        val sommer = db.customerDao().getAll().single { it.name == "TEST Familie Sommer" }
        val offer = db.offerDao().getAll().single { it.customerId == sommer.id }
        assertTrue("practice offer is a draft", offer.isDraft)
        val lines = db.offerLineItemDao().getForOffer(offer.id)
        assertEquals(761.0, lines.sumOf { it.quantity * it.unitPriceNet }, 0.001)
        assertTrue(lines.all { it.taxRateType == de.chc.rechnung.data.TaxRateType.STANDARD })
        assertEquals(144.59, Math.round(lines.sumOf { it.quantity * it.unitPriceNet } * 0.19 * 100) / 100.0, 0.001)
        assertTrue(lines.single { it.description == "Wand streichen" }.sourceProductId != null)
        // Catalogue prices stay empty: the practice price is on the line only.
        assertEquals(0.0, db.productDao().getAll().single { it.name == "Decke streichen" }.defaultUnitPriceNet, 0.0)
        val hv = db.customerDao().getAll().single { it.name == "TEST Hausverwaltung Ost GmbH" }
        assertEquals(null, db.invoiceDao().getAllForCustomer(hv.id).single().invoiceNumber)

        // Switching to the neutral package later (C21): nothing of Handwerk is removed; the Handwerk intro was a
        // package default, so it may be replaced; the user's own offer text still stays.
        val count = db.productDao().getAll().size
        PaketInstaller.apply(app, PaketInstaller.plan(app, PaketKatalog.NEUTRAL, mapOf(PaketKatalog.KU to "nein")), now = System.currentTimeMillis() + 1000)
        assertEquals(count, db.productDao().getAll().size)
        val s2 = app.settingsRepository.settingsFlow.first()
        assertEquals("Für unsere Leistungen berechnen wir Ihnen:", s2.introText)
        assertEquals("TEST Eigener Angebotstext", s2.offerIntroText)
        assertEquals(PaketKatalog.NEUTRAL.id, PaketInstaller.currentPackage(app)?.id)
        assertEquals(2, db.paketInstallationDao().getAll().size)
    }
}

@RunWith(AndroidJUnit4::class)
class PaketMigration36Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate35To36() {
        helper.createDatabase("p36.db", 35).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Familie Sommer', 'Lindenweg', '4', '68519', 'Viernheim', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10742')")
            close()
        }
        val db = helper.runMigrationsAndValidate("p36.db", 36, true, MIGRATION_35_36)
        db.query("SELECT name FROM customers").use { c -> c.moveToFirst(); assertEquals("TEST Familie Sommer", c.getString(0)) }
        db.query("SELECT COUNT(*) FROM package_installs").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }
}
