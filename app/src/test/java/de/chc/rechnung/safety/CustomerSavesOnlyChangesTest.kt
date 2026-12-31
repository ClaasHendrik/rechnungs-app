package de.chc.rechnung.safety

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.ClashAnswer
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 773: the customer form saves only what the user has changed, further addresses included. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class CustomerSavesOnlyChangesTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val base = Customer(name = "TEST Hof Berger", customerNumber = "98765", street = "TEST-Weg", houseNumber = "1", postalCode = "10115", city = "Berlin", phone = "+49 111")
    private val lager = AddressDraft(label = "TEST Lager", street = "TEST-Lagerweg", houseNumber = "5", postalCode = "12345", city = "TEST-Ort")

    private fun new(vararg extras: AddressDraft) = runBlocking { GuideSeed.base(app); CustomerAddressesStore.save(db, base.copy(customerNumber = (db.customerDao().allNumbers().maxOf { it.toLong() } + 1).toString()), AddressesState(extras.toList())) }
    private fun now(id: Long) = runBlocking { CustomerAddressesStore.stored(db, id)!! }
    private fun save(from: CustomerRecord, c: Customer, s: AddressesState, a: Map<String, ClashAnswer> = emptyMap()) =
        runBlocking { CustomerAddressesStore.saveChanges(db, c, s, CustomerParts.start(from, from), a) }

    @Test fun addressChangedElsewhereStays() {
        val id = new(lager); val opened = now(id)
        runBlocking { db.customerDao().upsert(opened.customer.copy(street = "TEST-Neuweg")) }
        assertTrue(save(opened, opened.customer.copy(phone = "+49 222"), AddressesState(opened.extras)).isEmpty())
        assertEquals("TEST-Neuweg" to "+49 222", now(id).customer.let { it.street to it.phone })
        assertEquals(opened.extras, now(id).extras)
    }
    @Test fun furtherAddressAddedElsewhereStays() {
        val id = new(lager); val opened = now(id)
        runBlocking { CustomerAddressesStore.save(db, opened.customer, AddressesState(opened.extras + lager.copy(label = "TEST Baustelle"))) }
        assertTrue(save(opened, opened.customer.copy(name = "TEST Hof Berger neu"), AddressesState(opened.extras)).isEmpty())
        assertEquals(listOf("TEST Lager", "TEST Baustelle"), now(id).extras.map { it.label })
    }
    @Test fun removingAndEditingAddressesStillWorks() {
        val id = new(lager, lager.copy(label = "TEST Baustelle")); val opened = now(id)
        assertTrue(save(opened, opened.customer, AddressesState(listOf(opened.extras[1].copy(street = "TEST-X")), removedIds = listOf(opened.extras[0].id))).isEmpty())
        assertEquals(listOf(opened.extras[1].copy(street = "TEST-X")), now(id).extras)
    }
    /** Another Rechnungsadresse was chosen here, the old one was corrected elsewhere: one question for all addresses, and none is lost. */
    @Test fun swapAndCorrectionIsOneQuestion() {
        val id = new(lager); val opened = now(id)
        runBlocking { db.customerDao().upsert(opened.customer.copy(houseNumber = "1a")) }
        val c = save(opened, opened.customer, AddressesState(opened.extras, billing = 0)).single()
        assertEquals("Adressen", c.label); assertEquals("nothing written", "1a", now(id).customer.houseNumber)
        assertTrue(save(opened, opened.customer, AddressesState(opened.extras, billing = 0), mapOf(c.key to ClashAnswer(c.storedValue, true))).isEmpty())
        assertEquals("TEST-Lagerweg", now(id).customer.street); assertEquals(listOf("Frühere Rechnungsadresse"), now(id).extras.map { it.label })
        assertEquals("SWAP", runBlocking { db.customerAddressDao().logOf(id) }.map { it.source }.single { it == "SWAP" })
    }
    /** An incomplete customer that is completed here; and one completed elsewhere is not made incomplete again. */
    @Test fun incompleteOnlyGoesOneWay() {
        val id = new(); runBlocking { db.customerDao().upsert(now(id).customer.copy(isDraft = true)) }
        val opened = now(id)
        assertTrue(save(opened, opened.customer.copy(isDraft = false), AddressesState()).isEmpty()); assertTrue(!now(id).customer.isDraft)
        assertTrue(save(opened, opened.customer.copy(notes = "TEST"), AddressesState()).isEmpty()); assertTrue(!now(id).customer.isDraft)
    }
    /** A column that is in no part would never be saved. */
    @Test fun everyColumnIsInAPart() {
        val other = Customer(0, "b", "b", "b", "b", "b", "b", "b", "b", "b", CustomerTaxStatus.NON_EU, false, "b", "b", "b", true, true, "b", "b", ContactRole.BEIDES, "b", false, 5, 5, "b")
        val plain = Customer(name = "a")
        val fields = Customer::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        fun same(a: Customer, b: Customer) = fields.filter { it.get(a) == it.get(b) }.map { it.name }.toSet()
        assertEquals("the two differ everywhere", setOf("id"), same(plain, other))
        for (swapped in listOf(true, false)) {
            var r = CustomerRecord(plain, emptyList()); CustomerParts.all(swapped).forEach { r = it.take(r, CustomerRecord(other, listOf(lager))) }
            // The change stamps are set by the database, not by a form.
            assertEquals(setOf("rev", "changedAt", "changedBy"), fields.map { it.name }.toSet() - same(r.customer, other)); assertEquals(listOf(lager), r.extras)
        }
    }

    /** The database refuses a number that is taken without an error; the customer must not vanish silently. */
    @Test fun takenNumberIsNeverLostSilently() {
        val taken = now(new()).customer.customerNumber
        assertTrue(runCatching { runBlocking { CustomerAddressesStore.save(db, base.copy(customerNumber = taken), AddressesState()) } }.isFailure)
    }

    private var open by mutableStateOf(true)
    @Test fun formAsksAndStoresTheAnswer() {
        val id = new()
        compose.setContent { RechnungTheme { if (open) CustomerEditorScreen(id, onDone = { open = false }) } }
        fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().isNotEmpty()
        compose.waitUntil(30_000) { there("Notizen") }
        compose.onNode(hasSetTextAction() and hasText("Notizen")).performScrollTo().performTextReplacement("TEST von hier"); compose.waitForIdle()
        runBlocking { db.customerDao().upsert(now(id).customer.copy(notes = "TEST von dort", email = "test@example.org")) }
        compose.onNode(hasText("Speichern")).performScrollTo().performClick()
        compose.waitUntil(30_000) { there("Inzwischen geändert") }
        assertEquals("TEST von dort", now(id).customer.notes)
        compose.onNode(hasText("Ihre Eingabe: TEST von hier", true)).performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        compose.waitUntil(30_000) { !there("Notizen") } // asking the screen lets the main thread catch up
        assertEquals("TEST von hier" to "test@example.org", now(id).customer.let { it.notes to it.email })
    }
}
