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
        // The tax id is the same; the address is offered only once schema 43 is in (KontorKontakteHandlers.addressesSupported).
        assertEquals(setOf("PHONE", "EMAIL"), c.differences.map { it.field }.toSet())

        // Only the phone was ticked: the e-mail and the address stay as they are.
        val a = K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(id, phone = "0123 456789"))))
        assertTrue(a.error, a.ok)
        val saved = app.database.customerDao().getById(id)!!
        assertEquals("0123 456789", saved.phone); assertEquals("", saved.email); assertEquals("TEST-Hauptstraße", saved.street)

        // Nothing fits → empty list, not an error.
        assertEquals(emptyList<K.Candidate>(), K.candidates(call(K.MATCH, K.queryJson(K.Query(name = "TEST Sonnenschein", postalCode = "00009")))))
        assertEquals("Diesen Kontakt gibt es in Kontor nicht mehr.", K.answer(call(K.SUPPLEMENT, K.supplementJson(K.Supplement(99999, phone = "1")))).error)
    }
}
