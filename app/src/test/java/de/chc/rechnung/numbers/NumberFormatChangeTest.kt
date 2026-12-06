/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.numbers

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.NumberFormat
import de.chc.rechnung.domain.NumberFormat.YearStyle
import de.chc.rechnung.domain.NumberFormats
import de.chc.rechnung.domain.NumberFormats.Kind
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Number formats in use: lock, change, yearly vs continuous counting, duplicate refusal, log. TEST data only. */
@RunWith(AndroidJUnit4::class)
class NumberFormatChangeTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val d26 = LocalDate.of(2026, 11, 3)
    private val d27 = LocalDate.of(2027, 1, 5)

    @Test fun formatsInUse(): Unit = runBlocking {
        GuideSeed.base(app)
        val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10960", name = "TEST Nummernkunde", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
        suspend fun issue(day: LocalDate) = app.invoiceRepository.finalize(GuideSeed.draft(app, cust), day).invoiceNumber!!

        // Steven: 2 digits + start number 36 before the first invoice → 2026-36; not locked yet.
        assertFalse(NumberFormats.isLocked(app, Kind.INVOICE))
        assertNull(NumberFormats.change(app, Kind.INVOICE, NumberFormat(digits = 2), d26))
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(nextInvoiceSequence = 36, numberSequenceYear = 2026))
        assertEquals("2026-36", issue(d26))
        assertTrue(NumberFormats.isLocked(app, Kind.INVOICE))
        assertEquals("2026-37", issue(d26))
        assertEquals("2027-01", issue(d27))                                     // yearly restart

        // Locked change (the screen asked three times): prefix + continuous counting, logged.
        assertNull(NumberFormats.change(app, Kind.INVOICE, NumberFormat(prefix = "RE", digits = 3, yearlyRestart = false), d27))
        assertEquals("RE-2027-038", issue(d27))                                 // continues above every issued number
        assertTrue(ExportLog.file(app).readText().contains("Nummernformat geändert"))

        // No year: always continuous, never a repeat.
        assertNull(NumberFormats.change(app, Kind.INVOICE, NumberFormat(prefix = "R", year = YearStyle.NONE, digits = 3), d27))
        assertEquals("R-039", issue(d27))

        // A format whose next number already exists is refused (an old number typed in by hand looks the same).
        suspend fun fakeOld(number: String) = app.database.invoiceDao().let { dao ->
            dao.upsert(dao.getAll().first().copy(id = 0, invoiceNumber = number, invoiceSeq = null, invoiceYear = null, isImported = true))
        }
        fakeOld("2027-40")
        assertNotNull(NumberFormats.change(app, Kind.INVOICE, NumberFormat(digits = 2), d27))
        assertNull(NumberFormats.change(app, Kind.INVOICE, NumberFormat(digits = 3), d27))
        assertEquals("2027-040", issue(d27))
        // Safety net at issue time: an existing text is skipped, never duplicated.
        fakeOld("2027-041")
        assertEquals("2027-042", issue(d27))

        // Offers and delivery notes have their own formats.
        assertNull(NumberFormats.change(app, Kind.OFFER, NumberFormat(prefix = "ANG", separator = "/"), d27))
        val offer = app.offerRepository.saveDraft(app.offerRepository.newDraft(cust, d27), listOf(
            de.chc.rechnung.data.OfferLineItem(offerId = 0, position = 0, description = "TEST", unitPriceNet = 1.0, taxRateType = de.chc.rechnung.data.TaxRateType.REDUCED)))
        assertEquals("ANG/2027/001", app.offerRepository.finalize(offer, d27).offerNumber)
        assertNotNull(NumberFormats.change(app, Kind.OFFER, NumberFormat(prefix = "Ä"), d27))
    }
}
