/* Stream D: first start – who sees it, walkthrough points, training and setup status. TEST data only. */
package de.chc.rechnung.roundD

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.onboarding.ErsterStart
import de.chc.rechnung.onboarding.ErsterStartTexte
import de.chc.rechnung.pakete.PaketKatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

class RundgangTest {
    @Test fun sevenPointsEveryPackage() {
        assertEquals(7, ErsterStartTexte.RUNDGANG.size)
        assertEquals(7, ErsterStartTexte.RUNDGANG.map { it.id }.distinct().size)
        val ids = ErsterStartTexte.RUNDGANG.map { it.id }.toSet()
        PaketKatalog.ALL.forEach { p ->
            assertTrue("${p.id} rewords only existing points", ids.containsAll(p.walkthrough.keys))
            val r = ErsterStartTexte.rundgang(p.walkthrough)
            assertEquals(ErsterStartTexte.RUNDGANG.map { it.id }, r.map { it.id })
        }
        assertTrue(ErsterStartTexte.rundgang(PaketKatalog.BRENNHOLZ.walkthrough).single { it.id == "rechnung" }.text.contains("Preistabelle"))
        // Steps point to routes, never to menu positions.
        (ErsterStartTexte.RUNDGANG.map { it.route } + ErsterStartTexte.AUFGABEN.map { it.route }).forEach { assertTrue(it, it.isNotBlank() && !it.contains("›")) }
    }
}

@RunWith(AndroidJUnit4::class)
class ErsterStartTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Before fun fresh() = runBlocking {
        AppDatabase.closeAndReset()
        app.settingsRepository.save(BusinessSettings())
        app.database.invoiceTemplateDao().upsert(InvoiceTemplate(name = "TEST Vordruck", mode = TemplateMode.FULL_LAYOUT,
            fieldPositionsJson = TemplateJson.encodeFieldPositions(TemplateJson.defaultOverlayFieldPositions()),
            lineItemColumnsJson = TemplateJson.encodeColumns(TemplateJson.defaultColumns()), isDefault = true))
        Unit
    }

    @Test fun onlyAFreshInstallSeesIt() = runBlocking {
        assertTrue(ErsterStart.shouldRun(app))
        ErsterStart.finish(app)
        assertFalse(ErsterStart.shouldRun(app))
    }

    @Test fun existingDataMarksStarted() = runBlocking {
        app.settingsRepository.save(BusinessSettings(businessName = "TEST Betrieb"))
        assertFalse(ErsterStart.shouldRun(app))
        app.settingsRepository.save(BusinessSettings())
        assertFalse("stays marked", ErsterStart.shouldRun(app))
    }

    @Test fun trainingAndSetupStatus() = runBlocking {
        val before = ErsterStart.training(app)
        assertFalse(before.hasPracticeData)
        assertTrue(before.done.isEmpty())
        // No package applied: the neutral practice data.
        val u = ErsterStart.createPracticeData(app)
        assertEquals(2, u.customers)
        val t = ErsterStart.training(app)
        assertTrue(t.hasPracticeData)
        // Converting the practice offer ticks the first task off.
        val db = app.database
        val offer = db.offerDao().getAll().single()
        val invoice = db.invoiceDao().getAll().single()
        db.offerDao().upsert(offer.copy(invoiceId = invoice.id))
        assertEquals(setOf("angebot"), ErsterStart.training(app).done)

        val e = ErsterStart.einrichtung(app)
        assertEquals(listOf("Name", "Anschrift", "Steuernummer oder USt-IdNr."), e.firmaFehlt)
        assertFalse(e.sicherung)
        assertTrue(e.uebungsdaten > 0)
        assertFalse(e.fertig)
        app.settingsRepository.save(BusinessSettings(businessName = "TEST Holzhandel", street = "Waldweg", postalCode = "67471", city = "Elmstein", taxNumber = "TEST 12/345/67890"))
        assertTrue(ErsterStart.einrichtung(app).firma)
        ErsterStart.mark(app, ErsterStart.EINGERICHTET_FLAG)
        assertTrue(ErsterStart.einrichtung(app).fertig)
    }
}
