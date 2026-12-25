package de.chc.rechnung.round767

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.ui.screens.ContactMatchCard
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorKontakteContract as K
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** M #48.2: a received e-invoice's seller → Kontor supplier, same matching as the Scanner. TEST data only. */
@RunWith(AndroidJUnit4::class)
class EInvoiceMatchCardTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun sellerIsSuggestedAndOnlyTickedDataIsTakenOver() {
        val id = runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Werkzeug Kaiser GmbH", postalCode = "00005",
            city = "TEST-Hafen", vatId = "DE111222333", contactRole = ContactRole.LIEFERANT)) }
        val q = K.Query(name = "TEST Werkzeug Kaiser GmbH", postalCode = "00005", city = "TEST-Hafen", email = "rechnung@test-kaiser.example",
            vatId = "DE111222333", role = "SUPPLIER")
        rule.setContent { RechnungTheme { ContactMatchCard(app, q, title = "Lieferant in Kontor") } }
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Das ist es")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("USt-IdNr./Steuernummer stimmt überein", substring = true).assertExists()
        rule.onNodeWithText("Das ist es").performClick(); rule.waitForIdle()
        rule.onNodeWithText("E-Mail: rechnung@test-kaiser.example (fehlt in Kontor)").assertExists()
        rule.onNodeWithText("Im Kontakt ergänzen").performClick()
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Im Kontakt ergänzt.")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("rechnung@test-kaiser.example", runBlocking { app.database.customerDao().getById(id)!!.email })
    }

    @Test fun aConfirmedSupplierIsRememberedAndShownDirectly() {
        val id = runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Farben Lutz", contactRole = ContactRole.LIEFERANT)) }
        // The query alone would find nothing (no shared data) – the stored confirmation still shows it.
        val q = K.Query(name = "TEST Ganz Anders AG", role = "SUPPLIER")
        var confirmed: Long? = id
        rule.setContent { RechnungTheme { ContactMatchCard(app, q, confirmedId = id, onConfirm = { confirmed = it }) } }
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Zugeordnet: TEST Farben Lutz")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Doch nicht zuordnen").performClick(); rule.waitForIdle()
        assertEquals(null, confirmed)
    }
}
