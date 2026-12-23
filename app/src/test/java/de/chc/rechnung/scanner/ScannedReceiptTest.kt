package de.chc.rechnung.scanner

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.ScannedReceipt
import de.chc.rechnung.belege.text.DocumentTextSuggestions.Suggestion
import de.chc.rechnung.data.TaxRateType
import de.chc.verbund.ScannerHandover
import de.chc.verbund.ScannerHandover.Art
import de.chc.verbund.ScannerHandover.Party
import de.chc.verbund.ScannerHandover.VatPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Map job 17: the values confirmed in the Scanner reach the receipt form; input from outside is checked. */
@RunWith(AndroidJUnit4::class)
class ScannedReceiptTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun beleg(
        name: String? = "TEST Baumarkt", date: String? = "2026-12-20", number: String? = "B-17", gross: String? = "119.00",
        vat: List<VatPart> = listOf(VatPart("19", "100.00", "19.00", "119.00")),
    ) = ScannerHandover(Art.BELEG, party = name?.let { Party(it) }, date = date, number = number, gross = gross, vat = vat)

    @Test fun allValuesAreTaken() {
        val r = ScannedReceipt.from(beleg(), today)!!
        assertEquals(ScannedReceipt("TEST Baumarkt", LocalDate.of(2026, 12, 20), "B-17", 119.0, TaxRateType.STANDARD), r)
    }

    @Test fun twoRatesThatAddUpBecomeASplit() {
        val r = ScannedReceipt.from(beleg(gross = "226.00", vat = listOf(
            VatPart("19", "100.00", "19.00", "119.00"), VatPart("7", "100.00", "7.00", null))), today)!!
        assertEquals(mapOf(TaxRateType.STANDARD to 119.0, TaxRateType.REDUCED to 107.0), r.perRate)
        assertNull(r.rate)
    }

    @Test fun taxLinesThatNoLongerFitTheCorrectedAmountAreIgnored() {
        // The Scanner lets the user correct the amount, the tax lines stay as read.
        val r = ScannedReceipt.from(beleg(gross = "120.00"), today)!!
        assertEquals(120.0, r.gross!!, 0.0)
        assertNull(r.rate)
        assertEquals(emptyMap<TaxRateType, Double>(), r.perRate)
    }

    @Test fun badValuesAreLeftOutOneByOne() {
        val r = ScannedReceipt.from(beleg(name = "  TEST\n\tMarkt\u202E " + "x".repeat(500), date = "2026-13-40",
            number = "   ", gross = "1e9", vat = listOf(VatPart("abc", "1", "2", "3"))), today)!!
        assertEquals(100, r.supplier!!.length)
        assertEquals("TEST Markt x", r.supplier!!.take(12))
        assertNull(r.date); assertNull(r.receiptNumber); assertNull(r.gross); assertNull(r.rate)
        for (bad in listOf("-5.00", "0.00", "NaN", "Infinity", "12,50", "1234567890.00", ""))
            assertNull(bad, ScannedReceipt.from(beleg(gross = bad), today)!!.gross)
        for (bad in listOf("1999-12-31", "2099-01-01", "gestern"))
            assertNull(bad, ScannedReceipt.from(beleg(date = bad), today)!!.date)
    }

    @Test fun otherKindsAndEmptyHandOversGiveNothing() {
        assertNull(ScannedReceipt.from(beleg().copy(art = Art.RECHNUNG_ALT), today))
        assertNull(ScannedReceipt.from(ScannerHandover(Art.BELEG), today))
    }

    @Test fun confirmedValuesWinAndMissingOnesAreStillRead() {
        val reading = Suggestion("Falsch GmbH", LocalDate.of(2026, 1, 1), 999.0, receiptNumber = "R-1", source = Suggestion().source)
        val confirmed = ScannedReceipt(supplier = "TEST Baumarkt", gross = 119.0)
        val rest = confirmed.rest(reading)!!
        assertNull(rest.supplier); assertNull(rest.gross)
        assertEquals(LocalDate.of(2026, 1, 1), rest.date); assertEquals("R-1", rest.receiptNumber)
        assertNull(ScannedReceipt("a", today, "n", 1.0).rest(reading))
        // Nothing confirmed: the reading stays as it was.
        assertEquals(reading, ScannedReceipt().rest(reading))
    }

    @Test fun aReadSplitIsOfferedOnlyWhenItFitsTheConfirmedAmount() {
        val split = mapOf(TaxRateType.STANDARD to 119.0, TaxRateType.REDUCED to 107.0)
        val reading = Suggestion(gross = 226.0, perRate = split)
        val all = ScannedReceipt("a", today, "n", 226.0)
        assertEquals(split, all.rest(reading)!!.perRate)
        assertNull(all.copy(gross = 100.0).rest(reading))
        assertNull(all.copy(rate = TaxRateType.STANDARD).rest(reading))
    }

    @Test fun valuesBelongToOneFileAndAreTakenOnce() {
        val file = "TEST-pdf".toByteArray()
        ScannedReceipt.remember(file, beleg())
        assertNull(ScannedReceipt.take("another".toByteArray()))
        assertNotNull(ScannedReceipt.take(file))
        assertNull(ScannedReceipt.take(file))
    }
}
