package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A finalized offer is duplicated from the editor and the copy opens as a draft (tablet). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
class OfferDuplicateUiTest : GuideHarness() {

    @Test
    fun duplicateOpensANewDraft() {
        seedBase()
        runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.offerRepository.saveDraft(
                Offer(customerId = customerId),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "Buche, ofenfertig", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))
            )
            app.offerRepository.finalize(id)
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        tap(rail("Angebote"))
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])

        waitForText("Als neues Angebot duplizieren")
        scrollTo(text("Als neues Angebot duplizieren"))
        tap(text("Als neues Angebot duplizieren"))

        waitForText("Angebot abschließen") // only a draft offers this button
    }
}
