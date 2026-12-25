package de.chc.rechnung.round725

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.BackupScreen
import de.chc.rechnung.ui.screens.CustomerEditorScreen
import de.chc.rechnung.ui.screens.HomeScreen
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.screens.ProductEditorScreen
import de.chc.rechnung.ui.screens.SettingsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Build 725 alignment pass: whole-screen shots at phone width (360 dp) with a very tall window, so a
 * full form fits in one picture and edges can be compared top to bottom. Output: build/guide-shots/725/
 * (set -Dshots.tag=before|after through the system property "align.tag"; default "after").
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h2200dp-xhdpi")
class AlignmentSurveyPhoneTest : AlignmentSurvey("phone")

/** Tablet width as on the pilot's 10" tablet in landscape (800 dp is the detail pane's order of size in portrait). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w800dp-h1800dp-mdpi")
class AlignmentSurveyTabletTest : AlignmentSurvey("tablet")

abstract class AlignmentSurvey(private val device: String) {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val tag = System.getProperty("align.tag") ?: "after"
    private val dir = "build/guide-shots/725/$tag/$device"

    private fun seed() = runBlocking {
        app.settingsRepository.markOnce("presetCustomersLoaded_v1")
        withContext(Dispatchers.IO) { app.database.clearAllTables() }
        GuideSeed.base(app)
        // The template seeding is guarded by one-time flags that survive clearAllTables between tests.
        val dao = app.database.invoiceTemplateDao()
        if (dao.observeAll().first().isEmpty()) dao.upsert(de.chc.rechnung.data.InvoiceTemplate(name = "TEST Komplette Rechnung", mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT))
    }

    private fun show(name: String, waitText: String, content: @Composable () -> Unit) {
        compose.setContent { RechnungTheme { content() } }
        // Some screens (preview, settings) never show the marker under Robolectric; take the shot anyway.
        runCatching { compose.waitUntil(8_000) { compose.onAllNodes(hasText(waitText, substring = true)).fetchSemanticsNodes().isNotEmpty() } }
        Thread.sleep(300); compose.waitForIdle()
        captureScreenRoboImage("$dir/$name.png")
    }

    private fun firstCustomer(): Long = runBlocking { app.database.customerDao().observeAll().first().first().id }

    @Test fun a_invoiceEditor() {
        seed()
        val id = runBlocking { GuideSeed.draft(app, firstCustomer()) }
        show("a_invoice_editor", "Positionen") { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) }
    }

    @Test fun b_offerEditor() {
        seed()
        show("b_offer_editor", "Positionen") { OfferEditorScreen(offerId = 0L, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
    }

    @Test fun c_orderEditor() {
        seed()
        val id = runBlocking { app.database.orderDao().upsert(Order(customerId = firstCustomer())) }
        show("c_order_editor", "Geliefert") { OrderEditorScreen(orderId = id, onDone = {}) }
    }

    @Test fun d_customerEditor() {
        seed()
        show("d_customer_editor", "Name") { CustomerEditorScreen(customerId = firstCustomer(), onDone = {}) }
    }

    @Test fun e_productEditor() {
        seed()
        val id = runBlocking { app.database.productDao().observeAll().first().first().id }
        show("e_product_editor", "Bezeichnung") { ProductEditorScreen(productId = id, onDone = {}) }
    }

    @Test fun f_home() {
        seed()
        runBlocking { GuideSeed.draft(app, firstCustomer()) }
        show("f_home", "Rechnung") {
            HomeScreen(onNewInvoice = {}, onNewCustomer = {}, onNewOffer = {}, onNewOrder = {}, onOpenInvoice = {}, onOpenDraft = {}, onOpenOrder = {}, onOpenOffer = {}, onOpenBackup = {})
        }
    }

    @Test fun g_settings() {
        seed()
        show("g_settings", "Startseite") { SettingsScreen() }
    }

    @Test fun h_backup() {
        seed()
        show("h_backup", "Sicherung") { BackupScreen(onBack = {}) }
    }

    @Test fun i_invoicePreview() {
        seed()
        val id = runBlocking { GuideSeed.draft(app, firstCustomer()) }
        show("i_invoice_preview", "Bearbeiten") { InvoicePreviewScreen(invoiceId = id, onBack = {}) }
    }

    @Test fun j_newCustomer() {
        seed()
        show("j_new_customer", "Name") { CustomerEditorScreen(customerId = 0L, onDone = {}) }
    }
}
