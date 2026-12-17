package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Build 737, module "Zeiten & Projekte": „Nicht abgerechnete Stunden“ over all projects (from the overview and from
 * Home) and the customer's projects in the Rechnungshistorie. Tablet and phone. TEST data only.
 */
abstract class Guide737Base : GuideHarness() {
    override val zeitenModule = true
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun openOptions() {
        if (phone) { waitFor(hasText("Mehr") and isSelectable()); tap(rail("Mehr")); tap(text("Optionen")) }
        else { waitFor(hasText("Optionen") and isSelectable()); tap(rail("Optionen")) }
        waitForText("Betrieb")
    }

    private fun seed() = runBlocking {
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10737", name = "TEST Familie Bauer", street = "Hauptstraße", houseNumber = "5", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10737" }.id
        val geselle = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Geselle", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit")))!!
        val meister = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Meister", unit = "Stunde", defaultUnitPriceNet = 68.0, catalogGroup = "Arbeitszeit")))!!
        fun offer(street: String, hours: Double): Long {
            val draft = runBlocking { app.offerRepository.newDraft(customerId) }.copy(
                deliveryAddressEnabled = true, deliveryStreet = street, deliveryHouseNumber = "8", deliveryPostalCode = "67471", deliveryCity = "Elmstein")
            return runBlocking {
                val id = app.offerRepository.saveDraft(draft, listOf(
                    OfferLineItem(offerId = 0, position = 0, description = "TEST Geselle", quantity = hours, unit = "Stunde", unitPriceNet = 55.0, taxRateType = TaxRateType.STANDARD, sourceProductId = geselle.id),
                    OfferLineItem(offerId = 0, position = 1, description = "TEST Meister", quantity = 4.0, unit = "Stunde", unitPriceNet = 68.0, taxRateType = TaxRateType.STANDARD, sourceProductId = meister.id),
                ))
                app.offerRepository.finalize(id); id
            }
        }
        val withProject = offer("Lindenweg", 20.0)
        offer("Am Hang", 12.0)
        val projectId = Zeiten.projectFromOffer(app, withProject)
        val today = LocalDate.now()
        fun e(day: LocalDate, s: Int, end: Int, pause: Int, p: Product, billable: Boolean = true, text: String = "") = TimeEntry(
            projectId = projectId, date = day, startMinute = s, endMinute = end, breakMinutes = pause, minutes = Zeiten.workedMinutes(s, end, pause)!!,
            productId = p.id, activity = p.name, hourlyRateNet = if (billable) p.defaultUnitPriceNet else 0.0, billable = billable, description = text)
        Zeiten.saveEntries(app, e(today.minusDays(1), 450, 960, 30, geselle, text = "Fliesen abgeschlagen"), listOf("TEST Klaus", "TEST Jan"))
        Zeiten.saveEntries(app, e(today, 450, 720, 0, geselle), listOf("TEST Klaus"))
        Zeiten.saveEntries(app, e(today, 480, 600, 0, meister), listOf("TEST Meister Bauer"))
        Zeiten.saveEntries(app, e(today, 720, 780, 0, geselle, billable = false).copy(activity = "Werkstatt"), listOf("TEST Jan"))
        Zeiten.saveProject(app, Project(name = "TEST Werkstatt (intern)"))
    }

    @Test fun offeneStunden() {
        seedBase(); seed()
        runBlocking {
            Zeiten.saveProject(app, Project(name = "TEST Hecke schneiden", customerId = app.database.customerDao().getAll().first { it.customerNumber == "10737" }.id))
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
        }
        startApp()
        waitForText("To Do")
        scrollTo(text("noch nicht abgerechnet", substring = true))
        waitForText("noch nicht abgerechnet", substring = true)
        shot(n("N737_01_home"), 1, text("noch nicht abgerechnet", substring = true))
        compose.onAllNodes(hasText("noch nicht abgerechnet", substring = true) and hasClickAction())[0].performScrollTo().performClick()
        compose.waitForIdle()
        waitForText("Abrechenbar, noch auf keiner Rechnung")
        waitFor(hasText("Rechnung erstellen") and hasClickAction())
        shot(n("N737_02_offene_stunden"), 2, text("Rechnung erstellen"))
        tap(compose.onAllNodes(hasText("Rechnung erstellen") and hasClickAction())[0])
        waitForText("Entwurf erstellen")
        tap(text("Entwurf erstellen"))
        // The dialog closes only once the draft exists ("Rechnung" alone is also in the dialog title).
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Entwurf erstellen")).fetchSemanticsNodes().isEmpty() }
        compose.waitForIdle()
        restartApp()
        openOptions()
        tap(text("App"))
        scrollTo(text("Zeiten & Projekte"))
        tap(text("Zeiten & Projekte"))
        waitForText("Alle ansehen ›")
        tap(text("Alle ansehen ›"))
        waitForText("In Rechnungsentwürfen")
        shot(n("N737_03_im_entwurf"), 3, text("In Rechnungsentwürfen"))
    }

    @Test fun kundenProjekte() {
        seedBase(); seed()
        runBlocking { GuideSeed.draft(app, app.database.customerDao().getAll().first { it.customerNumber == "10737" }.id) }
        startApp()
        if (phone) { waitFor(hasText("Kunden") and isSelectable()); tap(rail("Kunden")) } else tap(rail("Kunden"))
        tap(text("TEST Familie Bauer"))
        waitForText("Rechnungshistorie anzeigen")
        scrollTo(text("Rechnungshistorie anzeigen")); tap(text("Rechnungshistorie anzeigen"))
        waitForText("Projekte (Zeiten)")
        shot(n("N737_04_kunde_projekte"), 4, text("Projekte (Zeiten)"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide737TabletTest : Guide737Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide737PhoneTest : Guide737Base() { override val phone = true }
