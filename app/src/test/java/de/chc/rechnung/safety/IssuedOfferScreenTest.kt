package de.chc.rechnung.safety

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 771: an issued offer shows on screen the amount it was issued with, also after the tax setting changed. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h2200dp-xhdpi")
class IssuedOfferScreenTest {
    @get:Rule val compose = createMainThreadComposeRule()

    @Test fun totalAsIssued() {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val offer = runBlocking {
            GuideSeed.base(app)
            val cid = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = true))
            val line = OfferLineItem(offerId = 0, position = 0, description = "TEST", quantity = 1.0, unitPriceNet = 100.0, taxRateType = TaxRateType.STANDARD)
            val id = app.offerRepository.saveDraft(app.offerRepository.newDraft(cid), listOf(line))
            app.offerRepository.finalize(id)
            app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = false))
            id
        }
        compose.setContent { RechnungTheme { OfferEditorScreen(offerId = offer, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) } }
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Gesamt: 100,00", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
