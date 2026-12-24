package de.chc.rechnung.guide

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.onboarding.ErsterStart
import de.chc.rechnung.pakete.PaketKatalog
import de.chc.rechnung.ui.legal.LegalTexts
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Stream D: the first start on a fresh install – welcome, industry package, walkthrough (7 points), training page,
 * setup page. And: skipping goes straight into the app. Tablet and phone. TEST data only.
 */
abstract class GuideErsterStartBase : GuideHarness() {
    protected abstract val phone: Boolean
    // 745: fresh installs start with „Belege & Ausgaben“ off; the setup page offers it.
    override val belegeModule = false
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun freshInstall() = runBlocking {
        AppDatabase.closeAndReset()
        app.settingsRepository.save(BusinessSettings())
        app.settingsRepository.saveConsent(LegalTexts.VERSION)
        // The settings store outlives single tests here, so DefaultTemplates may think it already seeded: add one.
        app.database.invoiceTemplateDao().upsert(de.chc.rechnung.data.InvoiceTemplate(name = de.chc.rechnung.domain.DefaultTemplates.FORM_NAME,
            mode = de.chc.rechnung.data.TemplateMode.FORM_LAYOUT,
            fieldPositionsJson = de.chc.rechnung.data.TemplateJson.encodeFieldPositions(de.chc.rechnung.data.TemplateJson.defaultOverlayFieldPositions()),
            lineItemColumnsJson = de.chc.rechnung.data.TemplateJson.encodeColumns(de.chc.rechnung.data.TemplateJson.defaultColumns()), isDefault = true))
    }

    @Test fun ersterStartKomplett() {
        freshInstall()
        startApp()
        waitForText("Willkommen bei Kontor")
        shot(n("D01_willkommen"), 1, text("Einrichtung beginnen"))
        tap(text("Einrichtung beginnen"))

        typeNoFocus(field("Ihr Beruf oder Ihre Branche"), "Kaminholz")
        waitForText("Brennholz & Heizmaterial")
        tap(text("Brennholz & Heizmaterial"))
        tap(text("Ja – ich berechne keine Umsatzsteuer"))
        // A brand-new database answers the first queries a little later: wait for the preview.
        waitForText("Das ändert sich")
        scrollTo(text("Paket übernehmen")); tap(text("Paket übernehmen"))
        waitForText("Übernommen: Brennholz & Heizmaterial")
        scrollTo(text("Fertig")); tap(text("Fertig"))

        waitForText("Rundgang · 1 von 7")
        shot(n("D02_rundgang_start"), 2, text("Weiter"))
        repeat(3) { tap(text("Weiter")) }
        // Package wording (Brennholz) on point 4.
        waitForText("Rundgang · 4 von 7")
        waitForText("Preistabelle", substring = true)
        shot(n("D03_rundgang_rechnung"), 3, text("Rechnung schreiben"))
        repeat(3) { tap(text("Weiter")) }
        waitForText("Rundgang · 7 von 7")
        tap(text("Weiter zum Üben"))

        waitForText("Übungsdaten anlegen")
        tap(text("Übungsdaten anlegen"))
        // The tasks are on the page before the data exists; the button goes only once everything has been created.
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasText("Übungsdaten anlegen")).fetchSemanticsNodes().isEmpty() }
        waitForText("1. Angebot in eine Rechnung umwandeln")
        shot(n("D04_ueben"), 4, text("1. Angebot in eine Rechnung umwandeln"))
        runBlocking {
            val db = app.database
            assertEquals(3, db.customerDao().getAll().count { it.name.startsWith("TEST") })
            assertEquals(1, db.invoiceDao().getAll().size)
            assertEquals(1, db.offerDao().getAll().size)
        }
        scrollTo(text("Weiter zum Einrichten")); tap(text("Weiter zum Einrichten"))

        waitForText("Ihre Firmendaten")
        waitForText("Es fehlt: Name, Anschrift, Steuernummer oder USt-IdNr.")
        shot(n("D05_einrichten"), 5, text("Ihre Firmendaten"))
        // The red question before deleting; cancelled here (deleting itself is covered by PracticeData's own tests).
        val deleteButton = compose.onAllNodes(androidx.compose.ui.test.hasText("Übungsdaten löschen") and androidx.compose.ui.test.hasClickAction())[0]
        scrollTo(deleteButton); tap(deleteButton)
        waitForText("Übungsdaten löschen?")
        shot(n("D06_uebungsdaten_loeschen"), 6, text("Übungsdaten löschen?"))
        tap(text("Abbrechen"))
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Ja – Umstieg auf Kontor öffnen")).fetchSemanticsNodes().isNotEmpty())
        scrollTo(text("Ja, sammeln")); tap(text("Ja, sammeln"))
        waitForText("Eingeschaltet")
        assertTrue(de.chc.rechnung.Modules.belege)
        scrollTo(text("Fertig – Kontor ist eingerichtet")); tap(text("Fertig – Kontor ist eingerichtet"))
        runBlocking { assertTrue(ErsterStart.einrichtung(app).fertig) }

        // Re-openable from Hilfe.
        goTo("Erste Schritte")
        waitForText("Rundgang starten")
        shot(n("D07_erste_schritte"), 7, text("Rundgang starten"))
        runBlocking { assertEquals(PaketKatalog.BRENNHOLZ.id, app.database.paketInstallationDao().current()?.packageId) }
    }

    @Test fun ueberspringenGehtDirektInDieApp() {
        freshInstall()
        startApp()
        waitForText("Willkommen bei Kontor")
        tap(text("Überspringen – ich richte alles selbst ein"))
        waitFor(androidx.compose.ui.test.hasText("Start") and androidx.compose.ui.test.isSelectable())
        runBlocking { assertTrue(!ErsterStart.shouldRun(app)) }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class GuideErsterStartTabletTest : GuideErsterStartBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideErsterStartPhoneTest : GuideErsterStartBase() { override val phone = true }
