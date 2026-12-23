package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Without a default Vordruck the conversion is refused: the offer screen says why (phone). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class OfferRefusedMessageUiTest : GuideHarness() {
    override val phonePrefix = true

    @Test
    fun aRefusedConversionSaysWhy() {
        seedBase()
        runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.offerRepository.saveDraft(
                app.offerRepository.newDraft(customerId),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", unitPriceNet = 95.0, taxRateType = TaxRateType.entries.first()))
            )
            app.offerRepository.finalize(id)
            app.database.invoiceTemplateDao().clearDefaults()
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Angebote")
        waitForText("TEST Maria Beispiel", substring = true)
        tap(text("TEST Maria Beispiel", substring = true))
        waitForText("In Auftrag umwandeln")

        scrollTo(text("In Rechnung umwandeln"))
        tap(text("In Rechnung umwandeln"))
        waitForText("Es ist kein Vordruck als Standard festgelegt.", substring = true)
        scrollTo(text("Es ist kein Vordruck als Standard festgelegt.", substring = true))
        shot("OFFER_REFUSED_01", null, text("Es ist kein Vordruck", substring = true))
    }
}
