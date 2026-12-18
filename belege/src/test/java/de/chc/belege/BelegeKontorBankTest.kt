package de.chc.belege

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.domain.KontorLink
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Step 5, the Belege app's side: open invoices and payment booking go to Kontor; without Kontor nothing is booked. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeKontorBankTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val calls = mutableListOf<Bundle?>()

    @After fun reset() { KontorLink.call = { _, _, _ -> null } }

    @Test fun asksKontorAndShowsItsRefusal() = runBlocking {
        val entry = OpenInvoiceList.Entry(7, "2026-001", "TEST Maria Beispiel", 119.0)
        KontorLink.call = { _, method, extras ->
            when (method) {
                KontorBankContract.METHOD_OPEN_INVOICES -> Bundle().apply { putString(KontorBankContract.KEY_JSON, KontorBankContract.toJson(listOf(entry))) }
                KontorBankContract.METHOD_BOOK_PAYMENT -> { calls += extras
                    if (extras!!.getDouble(KontorBankContract.KEY_AMOUNT) > 0) Bundle().apply { putBoolean(KontorBankContract.KEY_OK, true) }
                    else Bundle().apply { putString(KontorBankContract.KEY_ERROR, "Der Betrag muss größer als 0 sein.") } }
                Verbund.METHOD_TAX_STATUS -> Bundle().apply { putBoolean(Verbund.KEY_KLEINUNTERNEHMER, true) }
                else -> null
            }
        }
        assertEquals(listOf(entry), OpenInvoiceList.load(app))
        PaymentBooking.book(app, 7, 119.0, LocalDate.of(2026, 12, 5), "Kontoauszug: TEST")
        assertEquals(7L, calls.single()!!.getLong(KontorBankContract.KEY_INVOICE_ID))
        assertEquals(LocalDate.of(2026, 12, 5).toEpochDay(), calls.single()!!.getLong(KontorBankContract.KEY_DATE))
        assertEquals("Der Betrag muss größer als 0 sein.", runCatching { PaymentBooking.book(app, 7, 0.0, LocalDate.of(2026, 12, 5), "") }.exceptionOrNull()?.message)
        assertEquals(true, KontorLink.kleinunternehmer(app))
    }

    @Test fun withoutKontorNothingIsBooked() = runBlocking {
        assertEquals(emptyList<OpenInvoiceList.Entry>(), OpenInvoiceList.load(app))
        assertTrue(runCatching { PaymentBooking.book(app, 7, 10.0, LocalDate.of(2026, 12, 5), "") }.exceptionOrNull()!!.message!!.startsWith("Kontor antwortet nicht"))
        assertEquals(false, app.settingsRepository.settingsFlow.first().isKleinunternehmer)
    }
}
