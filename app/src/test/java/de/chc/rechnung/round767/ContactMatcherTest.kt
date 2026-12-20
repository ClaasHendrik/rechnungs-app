package de.chc.rechnung.round767

import de.chc.rechnung.domain.ContactMatcher
import de.chc.rechnung.domain.ContactMatcher.Address
import de.chc.rechnung.domain.ContactMatcher.Contact
import de.chc.rechnung.domain.ContactMatcher.Query
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** M #48.2: matching a scanned name/address with Kontor's contacts. Pure Kotlin, TEST data only. */
class ContactMatcherTest {
    private val holz = Contact(1, "10001", "TEST Holzhandel Müller GmbH", Address("TEST-Hauptstraße", "5", "00001", "TEST-Dorf"),
        phone = "0123 456789", email = "info@test-holz.example", vatId = "DE 123 456 789", isCustomer = false, isSupplier = true)
    private val maria = Contact(2, "10002", "TEST Maria Beispiel", Address("TEST-Weg", "1", "00002", "TEST-Stadt"), email = "maria@test.example")
    private val werk = Contact(3, "10003", "TEST Werkstatt Schmidt", Address("TEST-Ring", "9", "00003", "TEST-Ort"), phone = "+49 555 123456",
        more = listOf(Address("TEST-Lagerweg", "2", "00004", "TEST-Nord")))
    private val all = listOf(holz, maria, werk)

    @Test fun taxIdWinsWhateverTheNameSays() {
        val hits = ContactMatcher.match(Query("Ganz anders AG", vatId = "de123456789"), all)
        assertEquals(1L, hits.first().contact.id)
        assertEquals("USt-IdNr./Steuernummer stimmt überein", hits.first().reasons.first())
    }

    @Test fun emailAndPhoneAreNormalised() {
        assertEquals(2L, ContactMatcher.match(Query(email = " MARIA@test.example "), all).single().contact.id)
        assertEquals(3L, ContactMatcher.match(Query(phone = "0555 / 12 34 56"), all).single().contact.id)
        assertEquals(1L, ContactMatcher.match(Query(phone = "+49 123 456789"), all).single().contact.id)
    }

    @Test fun nameWithTyposAndLegalFormPlusSamePlz() {
        val hits = ContactMatcher.match(Query("TEST Holzhandl Müller", Address(postalCode = "00001")), all)
        assertEquals(1L, hits.first().contact.id)
        assertTrue(hits.first().score >= ContactMatcher.MIN_SCORE)
    }

    @Test fun streetSpellingsAndFurtherAddresses() {
        assertEquals("teststr5", ContactMatcher.street("Test Straße", "5"))
        assertEquals(ContactMatcher.street("TEST-Hauptstr.", "5"), ContactMatcher.street("TEST-Hauptstraße", "5"))
        // Same address as a further (delivery) address of contact 3, name only roughly alike.
        val hits = ContactMatcher.match(Query("TEST Werkstatt", Address("TEST-Lagerweg", "2", "00004", "TEST-Nord")), all)
        assertEquals(3L, hits.first().contact.id)
    }

    @Test fun unrelatedOrEmptyFindsNothing() {
        assertEquals(emptyList<Any>(), ContactMatcher.match(Query("TEST Bäckerei Sonnenschein", Address(postalCode = "00009")), all))
        assertEquals(emptyList<Any>(), ContactMatcher.match(Query(), all))
        // A tax id shorter than a real one is ignored rather than matched by chance.
        assertEquals(emptyList<Any>(), ContactMatcher.match(Query(vatId = "123"), all))
    }

    @Test fun atMostThreeBestFirst() {
        val many = (1..6).map { Contact(100L + it, name = "TEST Holzhandel Müller Filiale $it", address = Address(postalCode = "00001")) } + holz
        val hits = ContactMatcher.match(Query("TEST Holzhandel Müller GmbH", Address(postalCode = "00001"), vatId = "DE123456789"), many)
        assertEquals(3, hits.size); assertEquals(1L, hits.first().contact.id)
    }

    @Test fun fastEnoughForThousands() {
        val big = (1..5000).map { Contact(it.toLong(), name = "TEST Kunde Nummer $it", address = Address("TEST-Weg", "$it", "0${10000 + it % 900}", "TEST")) }
        val t0 = System.nanoTime()
        ContactMatcher.match(Query("TEST Kunde Nummer 4711", Address("TEST-Weg", "4711", "0${10000 + 4711 % 900}")), big)
        assertTrue("took ${(System.nanoTime() - t0) / 1_000_000} ms", System.nanoTime() - t0 < 2_000_000_000L)
    }
}
