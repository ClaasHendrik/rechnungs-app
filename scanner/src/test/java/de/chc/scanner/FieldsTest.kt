package de.chc.scanner

import de.chc.scanner.core.Fields
import de.chc.scanner.core.Fields.Role
import de.chc.verbund.ScannerHandover.Art
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FieldsTest {
    private val today = LocalDate.of(2026, 12, 18)

    @Test fun oldOwnInvoiceKleinunternehmer() {
        val text = """
            TEST Brennholz · Waldweg 1 · 12345 TEST-Dorf
            TEST Kunde Meier
            Lindenstraße 12
            54321 TEST-Stadt
            Rechnung
            Rechnungsnummer: R-TEST-0469
            Rechnungsdatum: 03.11.2026
            Leistungsdatum: 28.10.2026
            2 rm Buche gespalten 33cm 95,00 190,00
            1 Pausch. Lieferung 25,00 25,00
            Gesamtbetrag 215,00 €
            Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.
            Zahlbar bis 17.11.2026
        """.trimIndent()
        val h = Fields.document(text, Art.RECHNUNG_ALT, today = today)
        assertEquals("TEST Kunde Meier", h.party?.name)
        assertEquals("Lindenstraße 12", h.party?.street)
        assertEquals("54321", h.party?.postalCode)
        assertEquals("TEST-Stadt", h.party?.city)
        assertEquals("R-TEST-0469", h.number)
        assertEquals("2026-11-03", h.date)
        assertEquals("2026-10-28", h.serviceDate)
        assertEquals("2026-11-17", h.dueDate)
        assertEquals("215.00", h.gross)
        assertEquals("215.00", h.net)
        assertTrue(h.vat.isEmpty())
        assertNull(h.paid)
        assertEquals(2, h.lines.size)
        assertEquals("Buche gespalten 33cm", h.lines[0].description)
        assertEquals("rm", h.lines[0].unit)
        assertEquals("95.00", h.lines[0].unitPrice)
        assertEquals("Lieferung", h.lines[1].description)
    }

    @Test fun invoiceWithVat() {
        val text = """
            TEST Kunde GmbH
            Hauptstr. 5a
            10115 TEST-Berlin
            Rechnung Nr. 2026-TEST-17 vom 01.12.2026
            Nettobetrag 100,00
            zzgl. 19 % USt 19,00
            Rechnungsbetrag 119,00 EUR
            Betrag dankend erhalten
        """.trimIndent()
        val h = Fields.document(text, Art.RECHNUNG_ALT, today = today)
        assertEquals("TEST Kunde GmbH", h.party?.name)
        assertEquals("2026-TEST-17", h.number)
        assertEquals("2026-12-01", h.date)
        assertEquals("119.00", h.gross)
        assertEquals("100.00", h.net)
        assertEquals(listOf("19"), h.vat.map { it.rate })
        assertEquals("19.00", h.vat[0].vat)
        assertEquals(true, h.paid)
    }

    @Test fun receiptWithTwoRates() {
        val text = """
            TEST Gartenmarkt
            Filiale TEST-Ort
            Blumenerde 2 x 4,99 9,98 A
            Kaffee 5,50 B
            SUMME EUR 15,48
            19% MwSt 9,98 1,59
            7% MwSt 5,50 0,36
            EC-Karte 15,48
            Beleg-Nr. 4711
            12.12.2026 10:14
        """.trimIndent()
        val h = Fields.document(text, Art.BELEG, today = today)
        assertEquals("TEST Gartenmarkt", h.party?.name)
        assertEquals("2026-12-12", h.date)
        assertEquals("15.48", h.gross)
        assertEquals("4711", h.number)
        assertEquals(setOf("19", "7"), h.vat.map { it.rate }.toSet())
        assertEquals(true, h.paid)
    }

    @Test fun customerListWithHeader() {
        val text = """
            Name            Straße            PLZ Ort              Telefon
            TEST Anna       Birkenweg 3       12345 TEST-Dorf      0123 456789
            TEST Bernd      Eichenallee 10b   23456 TEST-Stadt     0170 1234567
        """.trimIndent()
        val t = Fields.table(text, Art.KUNDEN)
        assertTrue(t.header)
        assertEquals(listOf(Role.NAME, Role.STREET, Role.PLZ_CITY, Role.PHONE), t.roles)
        val h = Fields.fromTable(t, Art.KUNDEN)
        assertEquals(2, h.customers.size)
        assertEquals("23456", h.customers[1].postalCode)
        assertEquals("TEST-Stadt", h.customers[1].city)
        assertEquals("0170 1234567", h.customers[1].phone)
    }

    @Test fun customerListWithoutHeaderIsGuessed() {
        val text = """
            TEST Anna       Birkenweg 3       12345    TEST-Dorf     anna@test.example
            TEST Bernd      Eichenallee 10    23456    TEST-Stadt    bernd@test.example
        """.trimIndent()
        val t = Fields.table(text, Art.KUNDEN)
        assertEquals(false, t.header)
        assertEquals(Role.NAME, t.roles[0]); assertEquals(Role.STREET, t.roles[1]); assertEquals(Role.PLZ, t.roles[2]); assertEquals(Role.EMAIL, t.roles[4])
        // The city column could not be guessed; the user maps it – then it is used.
        val fixed = t.copy(roles = t.roles.toMutableList().also { it[3] = Role.CITY })
        assertEquals("TEST-Dorf", Fields.fromTable(fixed, Art.KUNDEN).customers[0].city)
    }

    @Test fun priceList() {
        val text = """
            Artikel                    Einheit    Preis
            TEST Buche 33 cm           rm         95,00 €
            TEST Eiche 25 cm           rm         105,00 €
            TEST Anzündholz            Sack       6,50 €
        """.trimIndent()
        val t = Fields.table(text, Art.ARTIKEL)
        assertEquals(listOf(Role.PRODUCT, Role.UNIT, Role.PRICE), t.roles)
        val p = Fields.fromTable(t, Art.ARTIKEL).products
        assertEquals(3, p.size)
        assertEquals("105.00", p[1].price)
        assertEquals("Sack", p[2].unit)
    }

    @Test fun emptyTextGivesEmptySuggestion() {
        val h = Fields.document("", Art.BELEG, today = today)
        assertNull(h.gross); assertNull(h.party)
    }
}
