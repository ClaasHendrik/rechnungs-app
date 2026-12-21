package de.chc.rechnung.round767

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.verbund.KontorKontakteHandlers
import de.chc.verbund.KontorKontakteContract as K
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Kontor's answers to the Scanner's matching calls (M #48.2). TEST data only. */
@RunWith(AndroidJUnit4::class)
class KontorKontakteHandlersTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun call(method: String, arg: String) = K.json(KontorKontakteHandlers.call(app, method, arg))

    @Test fun matchShowsReasonsAndDifferencesAndSupplementWritesOnlyWhatWasTicked() = runBlocking {
        val id = app.database.customerDao().upsert(Customer(name = "TEST Holzhandel Müller GmbH", street = "TEST-Hauptstraße", houseNumber = "5",
            postalCode = "00001", city = "TEST-Dorf", vatId = "DE123456789", contactRole = ContactRole.LIEFERANT))
        app.database.customerDao().upsert(Customer(name = "TEST Maria Beispiel", postalCode = "00002"))

        val q = K.Query(name = "TEST Holzhandel Müller", street = "TEST-Neue Straße 7", postalCode = "00001", city = "TEST-Dorf",
            phone = "0123 456789", email = "info@test-holz.example", vatId = "DE 123 456 789", role = "SUPPLIER")
        val hits = K.candidates(call(K.MATCH, K.queryJson(q)))
        val c = hits.first()
        assertEquals(id, c.id); assertEquals("Lieferant", c.roleLabel)
        assertTrue(c.reasons.first().startsWith("USt-IdNr."))
        assertEquals(setOf("ADDRESS", "PHONE", "EMAIL"), c.differences.map { it.field }.toSet()) // the tax id is the same

        // Only the phone was ticked: the e-mail and the address stay as they are.
        val a = K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(id, phone = "0123 456789"))))
        assertTrue(a.error, a.ok)
        val saved = app.database.customerDao().getById(id)!!
        assertEquals("0123 456789", saved.phone); assertEquals("", saved.email); assertEquals("TEST-Hauptstraße", saved.street)

        // „Zusätzliche Adresse“: kept as a further delivery address, the Rechnungsadresse stays; then no longer a difference.
        assertTrue(K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(id, "ADDITIONAL", street = "TEST-Neue Straße 7", postalCode = "00001", city = "TEST-Dorf")))).ok)
        val more = app.database.customerAddressDao().addresses(id).single()
        assertEquals("TEST-Neue Straße", more.street); assertEquals("7", more.houseNumber); assertTrue(more.isDelivery)
        assertEquals("TEST-Hauptstraße", app.database.customerDao().getById(id)!!.street)
        assertTrue(K.candidates(call(K.MATCH, K.queryJson(q))).first().differences.none { it.field == "ADDRESS" })

        // „Adresse hat sich geändert“ + IBAN: new Rechnungsadresse, the old one in the background log; IBAN normalised.
        val moved = q.copy(street = "TEST-Ring 9", iban = "de89 3704 0044 0532 0130 00")
        assertEquals(setOf("ADDRESS", "PHONE", "EMAIL", "IBAN").minus("PHONE"), K.candidates(call(K.MATCH, K.queryJson(moved))).first().differences.map { it.field }.toSet())
        assertTrue(K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(id, "CHANGED", street = "TEST-Ring 9", postalCode = "00001", city = "TEST-Dorf",
            iban = "de89 3704 0044 0532 0130 00")))).ok)
        val now = app.database.customerDao().getById(id)!!
        assertEquals("TEST-Ring", now.street); assertEquals("9", now.houseNumber); assertEquals("DE89370400440532013000", now.iban)
        val log = app.database.customerAddressDao().logOf(id).single()
        assertEquals("TEST-Hauptstraße 5, 00001 TEST-Dorf", log.oldAddress); assertEquals("TEST-Ring 9, 00001 TEST-Dorf", log.newAddress); assertEquals("SCANNER", log.source)
        // Found again by the IBAN alone.
        assertEquals(id, K.candidates(call(K.MATCH, K.queryJson(K.Query(iban = "DE89370400440532013000")))).single().id)

        // Nothing fits → empty list, not an error.
        assertEquals(emptyList<K.Candidate>(), K.candidates(call(K.MATCH, K.queryJson(K.Query(name = "TEST Sonnenschein", postalCode = "00009")))))
        assertEquals("Diesen Kontakt gibt es in Kontor nicht mehr.", K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(99999, phone = "1")))).error)
    }
}
