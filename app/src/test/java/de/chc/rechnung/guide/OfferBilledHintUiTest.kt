package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Converting an offer whose project has billed hours asks first and says so (phone). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class OfferBilledHintUiTest : GuideHarness() {
    override val phonePrefix = true

    @Test
    fun bothConfirmationsSayThatHoursAreBilled() {
        seedBase()
        runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.offerRepository.saveDraft(
                app.offerRepository.newDraft(customerId),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Arbeit", quantity = 2.0, unit = "Stunde", unitPriceNet = 50.0, taxRateType = TaxRateType.STANDARD))
            )
            app.offerRepository.finalize(id)
            val project = Zeiten.projectFromOffer(app, id)
            app.database.timeEntryDao().upsert(TimeEntry(projectId = project, date = LocalDate.now(), minutes = 120, hourlyRateNet = 50.0))
            Zeiten.createInvoice(app, project, Zeiten.InvoiceMode.GROUPED)
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Angebote")
        waitForText("TEST Maria Beispiel", substring = true)
        tap(text("TEST Maria Beispiel", substring = true))
        waitForText("In Auftrag umwandeln")

        scrollTo(text("In Rechnung umwandeln"))
        tap(text("In Rechnung umwandeln"))
        waitForText("Bitte prüfen Sie die Rechnung.", substring = true)
        shot("OFFER_BILLED_01_rechnung", null, text("Umwandeln"))
        tap(text("Abbrechen"))

        scrollTo(text("In Auftrag umwandeln"))
        tap(text("In Auftrag umwandeln"))
        waitForText("Bitte prüfen Sie die Rechnung des Auftrags.", substring = true)
        shot("OFFER_BILLED_02_auftrag", null, text("Umwandeln"))
        tap(text("Abbrechen"))
        runBlocking { assertEquals(0, app.database.orderDao().observeAll().first().size) }
    }
}
