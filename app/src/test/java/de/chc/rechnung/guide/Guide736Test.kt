package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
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
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Build 736, module "Zeiten & Projekte": overview (with an offer without project in less weight), project with the
 * offered hours next to the recorded ones, entry form, and the button on the offer. Tablet and phone. TEST data only.
 */
abstract class Guide736Base : GuideHarness() {
    override val zeitenModule = true
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun openOptions() {
        if (phone) { waitFor(hasText("Mehr") and isSelectable()); tap(rail("Mehr")); tap(text("Optionen")) }
        else tap(rail("Optionen"))
        waitForText("Betrieb")
    }

    private fun seed() = runBlocking {
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10736", name = "TEST Familie Bauer", street = "Hauptstraße", houseNumber = "5", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10736" }.id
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

    @Test fun zeiten() {
        seedBase(); seed()
        startApp()
        openOptions()
        tap(text("App"))
        scrollTo(text("Zeiten & Projekte"))
        shot(n("N736_01_optionen"), 1, text("Zeiten & Projekte"))
        tap(text("Zeiten & Projekte"))
        waitForText("Laufende Projekte")
        shot(n("N736_02_uebersicht"), 2, text("Laufende Projekte"))
        tap(compose.onAllNodes(hasText("TEST Familie Bauer", substring = true) and hasClickAction())[0])
        waitForText("Laut Angebot", substring = true)
        shot(n("N736_03_projekt"), 3, text("Laut Angebot", substring = true))
        scrollTo(text("Rechnung erstellen"))
        shot(n("N736_04_projekt_zeiten"), 4, text("Rechnung erstellen"))
        tap(text("Rechnung erstellen"))
        waitForText("Entwurf erstellen")
        shot(n("N736_05_rechnung_dialog"), 5, text("Entwurf erstellen"))
        tap(text("Abbrechen"))
        scrollTo(compose.onAllNodes(hasText("Zeit erfassen") and hasClickAction())[0])
        tap(compose.onAllNodes(hasText("Zeit erfassen") and hasClickAction())[0])
        waitForText("Wer? (mehrere möglich)")
        shot(n("N736_06_zeit_erfassen"), 6, text("Wer? (mehrere möglich)"))
        scrollTo(text("Tätigkeit / Stundensatz"))
        shot(n("N736_07_zeit_satz"), 7, text("Tätigkeit / Stundensatz"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide736TabletTest : Guide736Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide736PhoneTest : Guide736Base() { override val phone = true }
