package de.chc.rechnung.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Pure rules of 0.6.1: amounts (D27), checks (D20), phone (D37), address split (D36), numbering (D13). */
class RulesTest {

    @Test fun amountsAreReadTheGermanWay() {
        assertEquals(1250.0, Amounts.parse("1.250")!!, 0.0)          // dot + 3 digits = thousands
        assertEquals(1234.5, Amounts.parse("1.234,50")!!, 0.0)
        assertEquals(12.5, Amounts.parse("12,5")!!, 0.0)
        assertEquals(12.5, Amounts.parse("12.5")!!, 0.0)              // other dot = decimal mark
        assertEquals(110.0, Amounts.parse("110,00 €")!!, 0.0)
        assertEquals(1250000.0, Amounts.parse("1.250.000")!!, 0.0)
        assertNull(Amounts.parse(""))
        assertNull(Amounts.parse("abc"))
        assertEquals("= 1.250,00\u00A0€", Amounts.recognisedHint("1.250", asEuro = true))
        assertNull(Amounts.recognisedHint("250", asEuro = true))
    }

    @Test fun postalCodesFollowTheCountry() {
        assertNull(Validation.postalCode("67471", "Deutschland"))
        assertNotNull(Validation.postalCode("6747", "Deutschland"))
        assertNull(Validation.postalCode("1010", "Österreich"))
        assertNotNull(Validation.postalCode("67471", "Österreich"))
        assertNull(Validation.postalCode("1234 AB", "Niederlande"))
        assertNull(Validation.postalCode("", "Deutschland"))         // missing PLZ: only a warning
    }

    @Test fun ibanBicTaxNumber() {
        assertNull(Validation.iban("DE02 1203 0000 0000 2020 51"))
        assertNotNull(Validation.iban("DE03 1203 0000 0000 2020 51"))   // wrong check digits
        assertNotNull(Validation.iban("DE02 1203"))
        assertNull(Validation.bic("BYLADEM1001"))
        assertNull(Validation.bic("GENODE61"))
        assertNotNull(Validation.bic("GENO"))
        assertNull(Validation.taxNumber("12/345/67890"))
        assertNotNull(Validation.taxNumber("12/345"))
        assertNull(Validation.vatId("DE123456789"))
        assertNotNull(Validation.vatId("DE12345"))
        assertNotNull(Validation.customerNumber("10a44"))
        assertNull(Validation.customerNumber("10044"))
    }

    @Test fun phoneIsStoredInternationally() {
        assertEquals("+49 123 456789", Validation.internationalPhone("0123 456789", "Deutschland"))
        assertEquals("+43 664 1234567", Validation.internationalPhone("0664 1234567", "Österreich"))
        assertEquals("+49 6328 123", Validation.internationalPhone("0049 6328 123", "Deutschland"))
        assertEquals("+49 6328 123", Validation.internationalPhone("+49 6328 123", "Deutschland"))
        assertEquals("", Validation.internationalPhone("", "Deutschland"))
    }

    @Test fun streetAndHouseNumberAreSplit() {
        assertEquals("Hauptstraße" to "1", Address.split("Hauptstraße 1"))
        assertEquals("Totenkopfstr." to "9a", Address.split("Totenkopfstr. 9a"))
        assertEquals("Am Hang" to "3-5", Address.split("Am Hang 3 - 5"))
        assertEquals("Haus Mittel" to "", Address.split("Haus Mittel"))
        assertEquals("Straße des 17. Juni" to "4", Address.split("Straße des 17. Juni 4"))
        assertEquals("Waldweg 1", Address.streetLine("Waldweg", "1"))
    }

    @Test fun numberSeriesPerDevice() {
        assertEquals("2027-001", InvoiceNumbers.format(2027, 1))
        assertEquals("2027-B-001", InvoiceNumbers.format(2027, 1, "B"))
        assertEquals(2027 to 12, InvoiceNumbers.parse("2027-B-012"))
        assertEquals("B", InvoiceNumbers.seriesOf("2027-B-012"))
        assertEquals("", InvoiceNumbers.seriesOf("2027-012"))
        assertEquals("27-B-012", InvoiceNumbers.compact("2027-B-012"))
        assertEquals("012", InvoiceNumbers.runningPart("2027-012"))
        assertEquals(true, InvoiceNumbers.isValidSeries(""))
        // 0.9.5 (Claas): "A" = main device when there are several, B–Z and 0–9 without O, I, 1 (33 codes).
        assertEquals(true, InvoiceNumbers.isValidSeries("A"))
        assertEquals(true, InvoiceNumbers.isValidSeries("7"))
        assertEquals(false, InvoiceNumbers.isValidSeries("a"))
        assertEquals(false, InvoiceNumbers.isValidSeries("AB"))
        assertEquals(33, InvoiceNumbers.SERIES_CODES.size)
        assertEquals(false, InvoiceNumbers.isValidSeries("O"))
        assertEquals(false, InvoiceNumbers.isValidSeries("I"))
        assertEquals(false, InvoiceNumbers.isValidSeries("1"))
        assertEquals("2027-7-003", InvoiceNumbers.format(2027, 3, "7"))
        assertEquals(2027 to 3, InvoiceNumbers.parse("2027-7-003"))
        assertEquals("7", InvoiceNumbers.seriesOf("2027-7-003"))
        assertEquals("7-003", InvoiceNumbers.runningPart("2027-7-003"))
        // Future-proof: up to 3 characters are read back (no migration needed beyond 36 devices).
        assertEquals("AB1", InvoiceNumbers.seriesOf("2027-AB1-003"))
        assertEquals(2027 to 1000, InvoiceNumbers.parse("2027-1000"))
    }

    @Test fun customerNumberSuggestion() {
        assertEquals("10001", CustomerNumbers.nextFree(emptyList()))
        assertEquals("10044", CustomerNumbers.nextFree(listOf("10000", "10043", "10002")))
    }

    @Test fun presetCsvIsRead() {
        val csv = "﻿Kundennummer;Name;Straße;Hausnr.;PLZ;Ort;Unsicher / Hinweis\n10000;Barverkauf;;;;;Sammelkunde\n10001;Schmitt;Breitenstein;3;67466;Breitenstein;\n"
        val list = PresetCustomers.parse(csv)
        assertEquals(2, list.size)
        assertEquals("10001", list[1].customerNumber)
        assertEquals("3", list[1].houseNumber)
        assertEquals("Bitte prüfen: Sammelkunde", list[0].notes)
        assertEquals("", list[1].notes)
    }
}
