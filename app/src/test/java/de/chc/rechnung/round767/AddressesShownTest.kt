package de.chc.rechnung.round767

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.ui.screens.AddressDraft
import de.chc.rechnung.ui.screens.AddressesState
import de.chc.rechnung.ui.screens.CustomerAddressesCard
import de.chc.rechnung.ui.screens.CustomerAddressesStore
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorTermineHandlers
import de.chc.verbund.KontorTermineContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Claas 20.12. ideas 1+2: further addresses on the customer page and as appointment places in Termine. TEST data only. */
@RunWith(AndroidJUnit4::class)
class AddressesShownTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun customer(): Long = runBlocking {
        CustomerAddressesStore.save(app.database, Customer(name = "TEST Hof Berger", street = "TEST-Hofweg", houseNumber = "2", postalCode = "00004", city = "TEST-Au"),
            AddressesState(listOf(AddressDraft(label = "Scheune", street = "TEST-Feldweg", houseNumber = "1", postalCode = "00004", city = "TEST-Au"),
                AddressDraft(label = "Büro", street = "TEST-Markt", houseNumber = "3", postalCode = "00005", city = "TEST-Stadt", isDelivery = false))))
    }

    @Test fun customerPageShowsAllAddresses() {
        val c = runBlocking { app.database.customerDao().getById(customer())!! }
        rule.setContent { RechnungTheme { CustomerAddressesCard(c) } }
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Scheune · Lieferadresse")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Rechnungsadresse · auch Lieferadresse").assertExists()
        rule.onNodeWithText("TEST-Hofweg 2, 00004 TEST-Au").assertExists()
        rule.onNodeWithText("TEST-Feldweg 1, 00004 TEST-Au").assertExists()
        rule.onNodeWithText("Büro").assertExists() // not a delivery address
    }

    @Test fun termineGetsOnlyTheDeliveryAddresses() {
        val id = customer()
        val k = C.kunden(C.json(KontorTermineHandlers.call(app, C.CUSTOMERS, null))).first { it.id == id }
        assertEquals(listOf(C.Place("Scheune", "TEST-Feldweg", "1", "00004", "TEST-Au")), k.places)
        // Round trip: an older Termine app simply ignores the field; a customer without places sends none.
        assertTrue(C.kunden(C.kundenJson(listOf(C.Kunde(9, name = "TEST Ohne")))).single().places.isEmpty())
    }

    @Test fun searchFindsACustomerByAFurtherAddress() {
        customer()
        rule.setContent { RechnungTheme { de.chc.rechnung.ui.screens.CustomersScreen(onOpenCustomer = {}, onOpenHistory = {}) } }
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("TEST Hof Berger")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Feldweg")
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Gefunden über: Scheune – TEST-Feldweg 1, 00004 TEST-Au")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("TEST Hof Berger").assertExists()
    }

    @Test fun newCustomerShowsACalmDuplicateHint() {
        customer()
        val direct = runBlocking { de.chc.rechnung.verbund.KontorKontakteHandlers.match(app, de.chc.verbund.KontorKontakteContract.Query(name = "TEST Hof Bergr", postalCode = "00004", city = "TEST-Au")) }
        assertTrue("matcher: $direct", direct.isNotEmpty())
        var opened: Long? = null
        rule.setContent { RechnungTheme { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            de.chc.rechnung.ui.screens.DuplicateHint(app, de.chc.rechnung.ui.screens.CustomerForm(name = "TEST Hof Bergr", postalCode = "00004", city = "TEST-Au"), onOpen = { opened = it }, pauseMs = 0)
        } } }
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText("vielleicht schon?", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodesWithText("TEST Hof Berger", substring = true).fetchSemanticsNodes().isNotEmpty())
        rule.onAllNodesWithText("Ansehen")[0].performClick(); rule.waitForIdle()
        assertTrue(opened != null)
        rule.onNodeWithText("Nein, ist neu").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("vielleicht schon?", substring = true).assertDoesNotExist()
    }
}
