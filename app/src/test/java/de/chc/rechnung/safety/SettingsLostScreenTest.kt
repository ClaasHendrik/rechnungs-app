package de.chc.rechnung.safety

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.ui.screens.SettingsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 773: on the real „Firmendaten & Steuer“ page after lost settings: the series is back, and saving confirms. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2400dp")
class SettingsLostScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun the_series_is_on_the_page_and_saving_confirms(): Unit = runBlocking {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        val customer = app.database.customerDao().upsert(Customer(name = "TEST Familie Kern"))
        val template = app.database.invoiceTemplateDao().upsert(InvoiceTemplate(name = "TEST Vordruck", mode = TemplateMode.FULL_LAYOUT))
        app.database.invoiceDao().upsert(Invoice(customerId = customer, templateId = template, status = InvoiceStatus.FINALIZED,
            invoiceNumber = "B-TEST-7", invoiceSeq = 7, invoiceYear = 2026, numberSeries = "B"))
        app.settingsRepository.importRaw(JSONObject("""{"check_to_confirm":{"t":"b","v":true}}"""))
        // After a total loss the page asks for the company data again before it saves; here they are already entered.
        app.settingsRepository.save(BusinessSettings(businessName = "TEST Holzhof", street = "Testweg", houseNumber = "1",
            postalCode = "67471", city = "Elmstein", taxNumber = "12/345/67890"))

        compose.setContent { RechnungTheme { SettingsScreen(onBack = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { runBlocking { app.settingsRepository.settingsFlow.first() }.numberSeriesCode == "B" }
        compose.waitForIdle()
        compose.onNodeWithText("Speichern").performScrollTo().performClick()
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Trotzdem speichern").fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithText("Trotzdem speichern").performClick()
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { !runBlocking { app.settingsRepository.settingsFlow.first() }.toConfirm }

        // A second „Speichern“ must not take the series away again.
        compose.waitForIdle()
        compose.onNode(hasText("Gespeichert ✓") or hasText("Speichern")).performScrollTo().performClick()
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Trotzdem speichern").fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithText("Trotzdem speichern").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals("B", app.settingsRepository.settingsFlow.first().numberSeriesCode)
    }
}
