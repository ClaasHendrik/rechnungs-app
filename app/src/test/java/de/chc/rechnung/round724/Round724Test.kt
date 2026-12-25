package de.chc.rechnung.round724

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.CrashReport
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.domain.PriceTableHints
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Build 724: tester feedback from a 360 dp Android 10 phone (Moto G7 Power). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Round724Test {
    @get:Rule val compose = createMainThreadComposeRule()
    private val dir = "build/guide-shots/724"
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun reset() = runBlocking {
        app.settingsRepository.markOnce("presetCustomersLoaded_v1")
        withContext(Dispatchers.IO) { app.database.clearAllTables() }
        app.settingsRepository.save(GuideSeed.COMPANY)
        CrashReport.clear(app)
    }

    @Test fun crashReportRoundTrip() {
        reset()
        CrashReport.write(app, Thread.currentThread(), IllegalStateException("TEST Absturz"))
        val text = CrashReport.pending(app)!!
        assertTrue(text.startsWith("Kontor Fehlerbericht"))
        assertTrue(text.contains("TEST Absturz"))
        assertTrue(text.contains("App: "))
        CrashReport.clear(app)
        assertNull(CrashReport.pending(app))
    }

    @Test fun crashDialogShot() {
        reset()
        CrashReport.write(app, Thread.currentThread(), IllegalStateException("TEST Absturz"))
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.CrashReportDialog() } }
        compose.onNodeWithText("Die App wurde unerwartet beendet").assertExists()
        compose.onNodeWithText("Fehlerbericht teilen").assertExists()
        captureScreenRoboImage("$dir/crash_dialog.png")
        compose.onNodeWithText("Verwerfen").performClick(); compose.waitForIdle()
        assertNull(CrashReport.pending(app))
    }

    @Test fun offerIntroOldDefaultReadsAsNew() = runBlocking {
        reset()
        app.settingsRepository.save(GuideSeed.COMPANY.copy(offerIntroText = BusinessSettings.OLD_OFFER_INTRO_TEXT))
        assertEquals(BusinessSettings.DEFAULT_OFFER_INTRO_TEXT, app.settingsRepository.settingsFlow.first().offerIntroText)
        assertTrue(BusinessSettings.DEFAULT_OFFER_INTRO_TEXT.endsWith("Gerne biete ich Ihnen Folgendes an:"))
        app.settingsRepository.save(GuideSeed.COMPANY.copy(offerIntroText = "TEST eigener Text"))
        assertEquals("TEST eigener Text", app.settingsRepository.settingsFlow.first().offerIntroText)
    }

    @Test fun priceTableWithoutEntriesIsNamed() {
        val empty = PriceMatrixGroup(id = 1, name = "TEST Holz groß", unitId = 1, axis0CategoryId = 10, axis1CategoryId = 11)
        val filled = PriceMatrixGroup(id = 2, name = "TEST Brennholz", unitId = 1, axis0CategoryId = 12)
        val names = PriceTableHints.withoutItems(listOf(empty, filled), mapOf(10L to listOf("a"), 12L to listOf("b")))
        assertEquals(listOf("TEST Holz groß"), names)
    }

    @Test fun invoiceEditorFitsPhone() {
        reset()
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasText("Leistungsdatum")).fetchSemanticsNodes().isNotEmpty() }
        captureScreenRoboImage("$dir/invoice_dates.png")
        compose.onNode(hasText("Anzahl Raten")).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("$dir/invoice_installments.png")
    }

    @Test fun deliveredOnUnconfirmedOrderAsksToConfirm() {
        reset()
        val orderId = runBlocking {
            val c = app.database.customerDao().upsert(Customer(name = "TEST Kunde", customerNumber = "10001", street = "TEST Weg", postalCode = "24937", city = "Flensburg"))
            app.database.orderDao().upsert(Order(customerId = c))
        }
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.OrderEditorScreen(orderId = orderId, onDone = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasText("Geliefert")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Geliefert")).performScrollTo()
        compose.waitForIdle()
        // The three stage switches are the last toggles on the screen; "Geliefert" is the last one.
        val count = compose.onAllNodes(isToggleable()).fetchSemanticsNodes().size
        compose.onAllNodes(isToggleable())[count - 1].performClick(); compose.waitForIdle()
        compose.onNodeWithText("Festschreiben und „Geliefert“").assertExists()
        captureScreenRoboImage("$dir/order_confirm_first.png")
        // Nothing was set before the confirmation.
        val order = runBlocking { app.database.orderDao().getWithLineItems(orderId)!!.order }
        assertNull(order.geliefertAt)
    }
}
