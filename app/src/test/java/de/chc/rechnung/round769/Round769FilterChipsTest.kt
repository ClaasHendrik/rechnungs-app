package de.chc.rechnung.round769

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.PaymentBooking
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** 769: the invoice list offers only filters with entries, and keeps the chosen one even when it runs empty. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class Round769FilterChipsTest : GuideHarness() {
    private fun chip(text: String) = hasText(text) and hasClickAction()
    private fun count(text: String) = compose.onAllNodes(hasText(text, substring = true) and hasClickAction()).fetchSemanticsNodes().size

    @Test fun onlyFiltersWithEntries_andTheChosenOneStays() {
        seedBase()
        val ids = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            listOf(2.0, 5.0).map { q -> GuideSeed.draft(app, c, qty = q).also { app.invoiceRepository.finalize(it) } }
        }
        startApp(); goTo("Rechnungen")
        waitFor(chip("Offen (2)"))
        compose.onNode(chip("Alle (2)")).assertIsDisplayed()
        listOf("Überfällig (", "Bezahlt (", "Storniert (", "Importiert (").forEach { assertEquals(it, 0, count(it)) }

        compose.onNode(chip("Offen (2)")).performClick()
        runBlocking {
            PaymentBooking.book(app, ids[0], 220.0, LocalDate.now(), "TEST")
            PaymentBooking.book(app, ids[1], 550.0, LocalDate.now(), "TEST")
        }
        waitFor(chip("Bezahlt (2)"))
        compose.onNode(chip("Offen (0)")).assertIsDisplayed()
        waitFor(hasText("Keine Rechnungen in der Ansicht", substring = true))
    }
}
