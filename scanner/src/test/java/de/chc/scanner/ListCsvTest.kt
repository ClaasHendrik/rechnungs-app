package de.chc.scanner

import de.chc.scanner.core.ListCsv
import org.junit.Assert.assertEquals
import org.junit.Test

class ListCsvTest {
    @Test fun splitsColumnsAtWideGaps() {
        val text = "Kunde      Ort          Telefon\nTEST Müller   TEST-Stadt   0123 456\n\n"
        assertEquals(listOf(listOf("Kunde", "Ort", "Telefon"), listOf("TEST Müller", "TEST-Stadt", "0123 456")), ListCsv.rows(text))
    }

    @Test fun guardsFormulasButKeepsNegativeAmounts() {
        assertEquals("'=SUMME(A1);-5,00;'-x\r\n", ListCsv.csv("=SUMME(A1)  -5,00  -x"))
    }

    @Test fun quotesCellsWithQuotes() {
        assertEquals("\"TEST \"\"Holz\"\"\";12,50\r\n", ListCsv.csv("TEST \"Holz\"   12,50"))
    }
}
