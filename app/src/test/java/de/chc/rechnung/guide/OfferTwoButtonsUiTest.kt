package de.chc.rechnung.guide

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Both convert buttons of an offer at the same moment: one document, no crash. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
class OfferTwoButtonsUiTest : GuideHarness() {

    @Test
    fun twoButtonsAtOnce() {
        seedBase()
        runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.offerRepository.saveDraft(
                app.offerRepository.newDraft(customerId),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", unitPriceNet = 95.0, taxRateType = TaxRateType.entries.first()))
            )
            app.offerRepository.finalize(id)
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Angebote")
        waitForText("TEST Maria Beispiel", substring = true)
        tap(text("TEST Maria Beispiel", substring = true))
        waitForText("In Auftrag umwandeln")

        val seen = java.util.concurrent.atomic.AtomicReference<Throwable?>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> seen.set(e) }
        val result = runCatching {
            compose.mainClock.autoAdvance = false
            val a = compose.onNode(hasText("In Rechnung umwandeln")).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            val b = compose.onNode(hasText("In Auftrag umwandeln")).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnUiThread { b(); a() }
            compose.mainClock.autoAdvance = true
            repeat(20) { Thread.sleep(100); compose.waitForIdle() }
        }
        Thread.setDefaultUncaughtExceptionHandler(before)
        assertEquals(null, result.exceptionOrNull() ?: seen.get())
        runBlocking {
            assertEquals(1, app.database.orderDao().observeAll().first().size + app.database.invoiceDao().observeAll().first().size)
        }
    }
}
