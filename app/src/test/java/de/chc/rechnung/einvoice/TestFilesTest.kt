package de.chc.rechnung.einvoice

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The sample files handed to testers (CHC-KON-Testdateien-Dateiformate) behave as their LIESMICH says. */
@RunWith(AndroidJUnit4::class)
class TestFilesTest {
    private fun res(name: String) = javaClass.classLoader!!.getResourceAsStream("einvoice/$name")!!.readBytes()
    private fun reason(name: String) = (runCatching { EInvoiceReader.read(res(name)) }.exceptionOrNull() as EInvoiceReader.NotAnEInvoice).message!!

    @Test fun samples() {
        val credit = EInvoiceReader.read(res("formats/02_E-Gutschrift_XRechnung_UBL.xml"))
        assertEquals("Gutschrift", credit.title); assertEquals("TEST-GS-0815", credit.number)
        assertTrue(reason("formats/07_ZUGFeRD_1.0_altes_Format.xml").contains("ZUGFeRD-1.0"))
        assertTrue(reason("formats/08_Bestellung_keine_Rechnung.xml").contains("keine bekannte E-Rechnung"))
        assertTrue(reason("formats/09_beschaedigte_Datei.xml").contains("kein gültiges XML"))
        assertTrue(reason("skia-sample.pdf").contains("normale PDF"))
    }
}
