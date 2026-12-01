package de.chc.rechnung.guide

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.ReceivedInvoices
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots for the 0.9.1 test case (received e-invoices, tablet). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class R091EmpfangTest : GuideHarness() {
    @Test fun empfang() {
        seedBase()
        runBlocking {
            val bytes = javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes()
            ReceivedInvoices.add(app, bytes, "TEST-RE-4711.xml")
        }
        startApp()
        tap(rail("Optionen")); waitForText("Betrieb")
        tap(compose.onAllNodes(androidx.compose.ui.test.hasText("App") and androidx.compose.ui.test.isSelectable())[0]); waitForText("Startseite")
        scrollTo(text("Empfangene E-Rechnungen"))
        shot("R91_01_optionen_empfang", 1, text("Empfangene E-Rechnungen"))
        tap(text("Empfangene E-Rechnungen"))
        waitForText("TEST Sägewerk Beispiel GmbH")
        shot("R91_02_liste", 1, desc("E-Rechnung öffnen"))
        tap(text("TEST Sägewerk Beispiel GmbH"))
        waitForText("Buche Rundholz 1 m")
        shot("R91_03_ansicht", 1, text("Von"))
        scrollTo(text("Bezahlen"))
        shot("R91_04_bezahlen", 1, text("Bezahlen"))
    }
}
