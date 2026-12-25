package de.chc.scanner

import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.core.PageText
import de.chc.scanner.ui.Kind
import de.chc.scanner.ui.ResultScreen
import de.chc.scanner.ui.StartScreen
import de.chc.verbund.ScannerHandover
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files

/** Screenshots for the web test protocol (app chip „Scanner“): `build/protocol-shots/<device>/SC_*.png`. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScannerShotsBase(private val device: String) {
    @get:Rule val rule = createMainThreadComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { RechnungTheme { content() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/protocol-shots/$device/$name.png")
    }

    @Test fun start() {
        val dir = Files.createTempDirectory("scan").toFile()
        val a = File(dir, "1766052000000").apply { mkdirs() }
        shot("SC_01_start") {
            StartScreen(listOf(a to 3), {}, {}, {}, {}) {
                de.chc.scanner.ui.QuotaCard(de.chc.scanner.core.Quota.fresh(java.time.LocalDate.of(2026, 12, 18)).take(1), null, true, true, true, {}, {},
                    today = java.time.LocalDate.of(2026, 12, 18))
            }
        }
    }

    @Test fun result() {
        val texts = listOf(PageText("Rechnung R-TEST-0469\nTEST Kunde\nGesamt 120,00 EUR", 88), PageText("TEST hanschrft", 37))
        shot("SC_02_ergebnis") { ResultScreen(texts, Kind.DOKUMENT, 412, {}, {}, {}, {}, {}, {}) }
    }

    @Test fun fieldsInvoice() {
        val text = "TEST Kunde Meier\nTEST-Weg 12\n54321 TEST-Stadt\nRechnungsnummer: R-TEST-0469\nRechnungsdatum: 03.11.2026\n" +
            "2 rm Buche gespalten 95,00 190,00\nGesamtbetrag 190,00 €\nGemäß § 19 UStG keine Umsatzsteuer"
        shot("SC_03_felder_rechnung") { de.chc.scanner.ui.FieldsScreen(text, 1, false, null, ScannerHandover.Art.RECHNUNG_ALT, null, false, {}, {}) }
    }

    @Test fun fieldsList() {
        val text = "Name      Straße        PLZ Ort           Telefon\nTEST Anna   TEST-Weg 3   12345 TEST-Dorf   0123 456789\nTEST Bernd   TEST-Allee 10b   23456 TEST-Stadt   0170 1234567"
        shot("SC_04_kundenliste") { de.chc.scanner.ui.FieldsScreen(text, 1, false, null, ScannerHandover.Art.KUNDEN, null, true, {}, {}) }
    }
}

/** TF 169: the match card – suggestion, then confirmed with the differences to take over (Kontor stand-in). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScannerMatchShotsBase(private val device: String) {
    @get:Rule val rule = createMainThreadComposeRule()
    private val receipt = "TEST Holzhandel Müller GmbH\nTEST-Hauptstraße 5 · 00001 TEST-Dorf\nTel.: 0123 / 456 789\ninfo@test-holz.example\n" +
        "USt-IdNr.: DE 123 456 789\nRechnung Nr. B-TEST-77\nDatum 03.11.2026\nGesamt 119,00 €\nIBAN: DE89 3704 0044 0532 0130 00"
    private val kontor = object : de.chc.scanner.core.Matching {
        override suspend fun match(q: de.chc.verbund.KontorKontakteContract.Query) = listOf(de.chc.verbund.KontorKontakteContract.Candidate(
            7, "10007", "TEST Holzhandel Müller GmbH", "TEST-Altweg 1, 00001 TEST-Dorf", "Lieferant", 100, listOf("USt-IdNr./Steuernummer stimmt überein"),
            listOf(de.chc.verbund.KontorKontakteContract.Difference("ADDRESS", "Adresse", "TEST-Altweg 1, 00001 TEST-Dorf", "TEST-Hauptstraße 5, 00001 TEST-Dorf"),
                de.chc.verbund.KontorKontakteContract.Difference("PHONE", "Telefon", "", "0123 / 456 789"),
                de.chc.verbund.KontorKontakteContract.Difference("IBAN", "IBAN", "", "DE89370400440532013000"))))
        override suspend fun supplement(s: de.chc.verbund.KontorKontakteContract.Supplement) =
            de.chc.verbund.KontorKontakteContract.Answer(de.chc.verbund.KontorKontakteContract.Candidate(s.id, name = "x"))
    }
    private fun shot(name: String) { rule.waitForIdle(); rule.onRoot().captureRoboImage("build/protocol-shots/$device/$name.png") }

    @Test fun matchCard() {
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(receipt, 1, false, null, ScannerHandover.Art.BELEG, null, true, {}, {}, matching = kontor) } }
        rule.waitUntil(3000) { rule.onAllNodesWithText("Das ist es").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Das ist es").performScrollTo(); shot("SC_05_passt_zu")
        rule.onNodeWithText("Das ist es").performClick(); rule.waitForIdle()
        rule.onNodeWithText("In Kontor ergänzen").performScrollTo(); shot("SC_06_ergaenzen")
    }
}

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ScannerMatchShotsPhoneTest : ScannerMatchShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class ScannerMatchShotsTabletTest : ScannerMatchShotsBase("tablet")

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ScannerShotsPhoneTest : ScannerShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class ScannerShotsTabletTest : ScannerShotsBase("tablet")
