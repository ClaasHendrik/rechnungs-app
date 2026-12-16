package de.chc.rechnung.numbers

import de.chc.rechnung.domain.InvoiceNumbers
import de.chc.rechnung.domain.NumberFormat
import de.chc.rechnung.domain.NumberFormat.YearStyle
import de.chc.rechnung.domain.OfferNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/** Number formats (Claas "Go" 06.12.2026): building blocks, defaults identical to the old fixed formats, limits. */
@RunWith(AndroidJUnit4::class) // org.json needs the Android runtime
class NumberFormatUnitTest {
    @Test fun defaultsReproduceOldFormats() {
        for (series in listOf("", "B")) for (seq in listOf(1, 36, 999, 1000)) {
            assertEquals(InvoiceNumbers.format(2026, seq, series), NumberFormat.INVOICE_DEFAULT.format(2026, seq, series))
            assertEquals("AN-" + InvoiceNumbers.format(2026, seq, series), OfferNumbers.format(2026, seq, series))
            assertEquals("LS-" + InvoiceNumbers.format(2026, seq, series), NumberFormat.DELIVERY_NOTE_DEFAULT.format(2026, seq, series))
        }
    }

    @Test fun buildingBlocks() {
        assertEquals("2026-36", NumberFormat(digits = 2).format(2026, 36))                                   // Steven
        assertEquals("RE-2026-0001", NumberFormat(prefix = "RE", digits = 4).format(2026, 1))
        assertEquals("RE/26/B/001", NumberFormat(prefix = "RE", year = YearStyle.SHORT, separator = "/").format(2026, 1, "B"))
        assertEquals("RE00042", NumberFormat(prefix = "RE", year = YearStyle.NONE, separator = "", digits = 5).format(2026, 42))
        assertEquals("2026100", NumberFormat(separator = "").format(2026, 100))
        assertEquals("1000", NumberFormat(year = YearStyle.NONE, digits = 2).format(2026, 1000))
    }

    @Test fun noYearAlwaysCountsOn() {
        assertEquals(false, NumberFormat(year = YearStyle.NONE, yearlyRestart = true).restartsYearly)
        assertEquals(true, NumberFormat().restartsYearly)
    }

    @Test fun limits() {
        assertNull(NumberFormat(prefix = "RE2").problem())
        assertNotNull(NumberFormat(prefix = "RECHNUNGEN").problem())          // > 8
        assertNotNull(NumberFormat(prefix = "RÜ").problem())                  // umlaut
        assertNotNull(NumberFormat(digits = 7).problem())
        assertNotNull(NumberFormat(separator = "_").problem())
        assertNotNull(NumberFormat(prefix = "RE2", separator = "").problem()) // RE22026001 would blur
        assertNull(NumberFormat(prefix = "RE2", separator = "", year = YearStyle.NONE).problem())
    }

    @Test fun storedFormRoundTripsAndFallsBack() {
        val f = NumberFormat(prefix = "RE", year = YearStyle.SHORT, separator = "/", digits = 4, yearlyRestart = false)
        assertEquals(f, NumberFormat.parse(f.toJson(), NumberFormat.INVOICE_DEFAULT))
        assertEquals(NumberFormat.INVOICE_DEFAULT, NumberFormat.parse("", NumberFormat.INVOICE_DEFAULT))
        assertEquals(NumberFormat.INVOICE_DEFAULT, NumberFormat.parse("{kaputt", NumberFormat.INVOICE_DEFAULT))
    }

    @Test fun paperFormsPrintFullNumberForCustomFormats() {
        assertEquals("036", InvoiceNumbers.runningPart("2026-036"))
        assertEquals("RE-2026-036", InvoiceNumbers.runningPart("RE-2026-036"))
        assertEquals("RE-2026-036", InvoiceNumbers.compact("RE-2026-036"))
    }
}
