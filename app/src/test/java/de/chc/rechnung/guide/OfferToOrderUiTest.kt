package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Accepted offer -> order in the real app: button, confirmation for the project, order editor, "Auftrag öffnen". */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class OfferToOrderUiTest : GuideHarness() {

    @Test
    fun convertAnOfferIntoAnOrder() {
        seedBase()
        runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.offerRepository.saveDraft(
                app.offerRepository.newDraft(customerId),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", unitPriceNet = 95.0, taxRateType = TaxRateType.entries.first()))
            )
            app.offerRepository.finalize(id)
            Zeiten.projectFromOffer(app, id)
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Angebote")
        waitForText("TEST Maria Beispiel", substring = true)
        tap(text("TEST Maria Beispiel", substring = true))

        waitForText("In Auftrag umwandeln")
        scrollTo(text("In Auftrag umwandeln"))
        shot("OFFER_ORDER_01_knopf", null, text("In Auftrag umwandeln"))
        tap(text("In Auftrag umwandeln"))
        waitForText("gehört danach zum Auftrag", substring = true)
        shot("OFFER_ORDER_02_rueckfrage", null, text("Umwandeln"))
        tap(text("Umwandeln"))

        waitFor(hasText("Bestätigt", substring = true))
        shot("OFFER_ORDER_03_auftrag", null)
        runBlocking { assertEquals(1, app.database.orderDao().observeAll().first().size) }

        // Back on the offer: one way on, into the order.
        tap(desc("Zurück"))
        waitForText("Auftrag öffnen")
        scrollTo(text("Auftrag öffnen"))
        compose.onNode(hasText("In Rechnung umwandeln")).assertDoesNotExist()
        shot("OFFER_ORDER_04_angebot", null, text("Auftrag öffnen"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OfferToOrderUiTestPhone : OfferToOrderUiTest() { override val phonePrefix = true }
