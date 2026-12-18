package de.chc.scanner

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import de.chc.scanner.core.Handover
import de.chc.verbund.ScannerHandover
import de.chc.verbund.ScannerHandover.Art
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HandoverTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun kontorIntentCarriesJsonAndReadablePdf() {
        val pdf = File(context.filesDir, "scans/1/Scan_TEST.pdf").apply { parentFile!!.mkdirs(); writeText("%PDF-TEST") }
        val h = ScannerHandover(Art.BELEG, party = ScannerHandover.Party("TEST Gartenmarkt"), gross = "15.48")
        val i = Handover.intentForKontor(context, "de.chc.rechnung.unterwegs", h, pdf)
        assertEquals(ScannerHandover.ACTION, i.action)
        assertEquals("de.chc.rechnung.unterwegs", i.`package`)
        assertEquals(h, ScannerHandover.fromJson(i.getStringExtra(ScannerHandover.EXTRA_JSON)))
        assertEquals("content", i.data?.scheme)
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun noTrustedKontorInTests() {
        // Robolectric has no sibling app installed: the Scanner must fall back to „Teilen“.
        assertFalse(Handover.kontorAvailable(context))
    }

    @Test fun listCsvHasGermanHeaderAndGuardsFormulas() {
        val h = ScannerHandover(Art.KUNDEN, customers = listOf(ScannerHandover.Party("=TEST Anna", "Birkenweg 3", "12345", "TEST-Dorf")))
        assertEquals("Name;Straße;PLZ;Ort;Telefon;E-Mail\r\n'=TEST Anna;Birkenweg 3;12345;TEST-Dorf;;\r\n", Handover.csv(h))
        val p = ScannerHandover(Art.ARTIKEL, products = listOf(ScannerHandover.Product("TEST Buche", "rm", "95.00")))
        assertEquals("Bezeichnung;Einheit;Preis\r\nTEST Buche;rm;95,00\r\n", Handover.csv(p))
    }
}
