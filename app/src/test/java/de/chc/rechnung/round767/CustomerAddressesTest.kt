package de.chc.rechnung.round767

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.ui.screens.AddressDraft
import de.chc.rechnung.ui.screens.AddressesState
import de.chc.rechnung.ui.screens.CustomerAddressesSection
import de.chc.rechnung.ui.screens.CustomerAddressesStore
import de.chc.rechnung.ui.screens.CustomerForm
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Claas 20.12.2026: several delivery addresses, exactly one Rechnungsadresse, changes logged in the background. TEST data only. */
@RunWith(AndroidJUnit4::class)
class CustomerAddressesTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun extrasAreSavedAndAChosenRechnungsadresseSwapsWithLog() = runBlocking {
        val db = app.database
        val base = Customer(name = "TEST Holz GmbH", street = "TEST-Altweg", houseNumber = "1", postalCode = "00001", city = "TEST-Dorf")
        val lager = AddressDraft(label = "Lager Nord", street = "TEST-Lagerweg", houseNumber = "9", postalCode = "00002", city = "TEST-Stadt")
        val id = CustomerAddressesStore.save(db, base, AddressesState(listOf(lager, AddressDraft(), lager.copy(label = "Baustelle", street = "TEST-Bauweg"))))
        assertEquals(2, db.customerAddressDao().addresses(id).size) // the blank one is dropped
        assertTrue(db.customerAddressDao().logOf(id).isEmpty())      // a new customer: nothing to log

        // „Lager Nord“ becomes the Rechnungsadresse: values swap, the old one stays as a further address.
        val state = CustomerAddressesStore.load(db, id)
        val saved = db.customerDao().getById(id)!!.copy(mainIsDelivery = false)
        CustomerAddressesStore.save(db, saved, state.copy(billing = 0))
        val c = db.customerDao().getById(id)!!
        assertEquals("TEST-Lagerweg", c.street); assertEquals("00002", c.postalCode); assertTrue(c.mainIsDelivery)
        val extras = db.customerAddressDao().addresses(id)
        val old = extras.first { it.street == "TEST-Altweg" }
        assertEquals("Frühere Rechnungsadresse", old.label); assertFalse(old.isDelivery)
        val log = db.customerAddressDao().logOf(id).single()
        assertEquals("SWAP", log.source); assertEquals("TEST-Altweg 1, 00001 TEST-Dorf", log.oldAddress)

        // Removing an address and editing the main one: removed, and logged as EDIT.
        val s2 = CustomerAddressesStore.load(db, id)
        val bau = s2.extras.first { it.street == "TEST-Bauweg" }
        CustomerAddressesStore.save(db, c.copy(street = "TEST-Neuweg"), s2.copy(extras = s2.extras - bau, removedIds = listOf(bau.id)))
        assertEquals(1, db.customerAddressDao().addresses(id).size)
        assertEquals(listOf("SWAP", "EDIT"), db.customerAddressDao().logOf(id).map { it.source })
    }

    @Test fun onlyOneRechnungsadresseCanBeTicked() {
        var state by mutableStateOf(AddressesState(listOf(AddressDraft(label = "Lager", street = "TEST-Weg"))))
        compose.setContent { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) { CustomerAddressesSection(CustomerForm(name = "TEST Kunde"), {}, state, { state = it }) } }
        compose.onNodeWithContentDescription("Lager: Rechnungsadresse").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Adresse oben: Rechnungsadresse").performClick() // untick
        compose.waitForIdle()
        assertEquals(-2, state.billing)
        compose.onNodeWithContentDescription("Lager: Rechnungsadresse").performScrollTo().assertIsEnabled().performClick()
        assertEquals(0, state.billing)
        compose.onNodeWithContentDescription("Adresse oben: Rechnungsadresse").assertIsNotEnabled()
    }

    @Test fun privacyRequestAlsoRemovesIbanFurtherAddressesAndLog() = runBlocking {
        val db = app.database
        val id = CustomerAddressesStore.save(db, Customer(name = "TEST Privat Anna", street = "TEST-Weg", postalCode = "00003", city = "TEST-Ort",
            iban = "DE89370400440532013000"), AddressesState(listOf(AddressDraft(street = "TEST-Lieferweg", city = "TEST-Ort"))))
        CustomerAddressesStore.save(db, db.customerDao().getById(id)!!.copy(street = "TEST-Neuweg"), CustomerAddressesStore.load(db, id))
        assertEquals(1, db.customerAddressDao().logOf(id).size)
        de.chc.rechnung.domain.CustomerPrivacy.anonymise(app, id)
        val c = db.customerDao().getById(id)!!
        assertEquals("", c.iban); assertEquals("TEST-Neuweg", c.street) // the Rechnungsadresse stays
        assertTrue(db.customerAddressDao().addresses(id).isEmpty())
        assertTrue(db.customerAddressDao().logOf(id).isEmpty())
    }
}
