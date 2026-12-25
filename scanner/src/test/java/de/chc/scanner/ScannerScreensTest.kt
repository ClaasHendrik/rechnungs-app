package de.chc.scanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.scanner.core.PageText
import de.chc.scanner.ui.Kind
import de.chc.scanner.ui.ResultScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.StartScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScannerScreensTest {
    @get:Rule val rule = createMainThreadComposeRule()
    private val shots = "build/scanner-shots"

    @Test fun startScreen() {
        val dir = Files.createTempDirectory("scan").toFile()
        val a = File(dir, "1766052000000").apply { mkdirs() }
        rule.setContent { RechnungTheme { StartScreen(listOf(a to 3), {}, {}, {}, {}) {
            de.chc.scanner.ui.QuotaCard(de.chc.scanner.core.Quota.fresh(java.time.LocalDate.of(2026, 12, 18)).take(1), null, true, true, true, {}, {},
                today = java.time.LocalDate.of(2026, 12, 18))
        } } }
        rule.onNodeWithText("Noch 4 von 5 Scans im Dezember").assertExists()
        rule.onNodeWithText("Starttag wählen").assertExists()
        rule.onNodeWithText("Seiten fotografieren").assertExists()
        rule.onNodeWithText("3 Seiten").assertExists()
        rule.onRoot().captureRoboImage("$shots/start.png")
    }

    /** Storyboard proposal 3: without Kontor the shared notice names only what is missing; with Kontor nothing shows. */
    @Test fun kontorNoticeOnlyWithoutKontor() {
        var trusted by androidx.compose.runtime.mutableStateOf(false)
        rule.setContent { RechnungTheme { androidx.compose.runtime.key(trusted) { de.chc.scanner.ui.ScannerKontorNotice() } } }
        rule.onNodeWithText("Scanner arbeitet auch ohne Kontor").assertExists()
        rule.onNodeWithText("Ohne Kontor fehlt nur eins", substring = true).assertExists()
        rule.onNodeWithText("Kontor installieren").assertExists()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = org.robolectric.Shadows.shadowOf(ctx.packageManager)
        val sig = arrayOf(android.content.pm.Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(ctx.packageName).signatures = sig
        pm.installPackage(android.content.pm.PackageInfo().apply {
            packageName = "de.chc.rechnung"; signatures = sig
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "de.chc.rechnung" }
        })
        trusted = true; rule.waitForIdle()
        rule.onNodeWithText("Scanner arbeitet auch ohne Kontor").assertDoesNotExist()
    }

    @Test fun resultWithHandwritingNote() {
        val texts = listOf(PageText("Rechnung R-TEST-0469\nTEST Kunde\nGesamt 120,00 EUR", 88), PageText("TEST hanschrft", 37))
        rule.setContent { RechnungTheme { ResultScreen(texts, Kind.DOKUMENT, 412, {}, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText("Handschrift erkannt", substring = true).assertExists()
        rule.onNodeWithText("PDF teilen").assertExists()
        rule.onRoot().captureRoboImage("$shots/result.png")
    }

    @Test fun fieldsForOldInvoice() {
        val text = "TEST Kunde Meier\nLindenstraße 12\n54321 TEST-Stadt\nRechnungsnummer: R-TEST-0469\nRechnungsdatum: 03.11.2026\n" +
            "2 rm Buche gespalten 95,00 190,00\nGesamtbetrag 190,00 €\nGemäß § 19 UStG keine Umsatzsteuer"
        var taken: de.chc.verbund.ScannerHandover? = null
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(text, 1, false, null, de.chc.verbund.ScannerHandover.Art.RECHNUNG_ALT, null, false, { taken = it }, {}) } }
        rule.onNodeWithText("R-TEST-0469").assertExists()
        rule.onRoot().captureRoboImage("$shots/fields-invoice.png")
        rule.onNodeWithText("Übernehmen").performClick()
        assertEquals("54321", taken?.party?.postalCode)
        assertEquals("190.00", taken?.gross)
    }

    @Test fun fieldsForCustomerList() {
        val text = "Name      Straße        PLZ Ort           Telefon\nTEST Anna   Birkenweg 3   12345 TEST-Dorf   0123 456789\nTEST Bernd   Eichenallee 10b   23456 TEST-Stadt   0170 1234567"
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(text, 1, false, null, de.chc.verbund.ScannerHandover.Art.KUNDEN, null, true, {}, {}) } }
        rule.onNodeWithText("2 Kunden werden übernommen.").assertExists()
        rule.onRoot().captureRoboImage("$shots/fields-list.png")
    }

    @Test fun savedTextRoundTrips() {
        val dir = Files.createTempDirectory("scan").toFile()
        val texts = listOf(PageText("TEST Seite 1", 90), PageText("TEST Seite 2", 41))
        ScanModel.save(dir, texts, Kind.LISTE)
        assertEquals(texts to Kind.LISTE, ScanModel.load(dir))
    }
}
