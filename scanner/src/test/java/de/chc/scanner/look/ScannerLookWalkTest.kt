package de.chc.scanner.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.*
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.core.PageText
import de.chc.scanner.ui.FieldsScreen
import de.chc.scanner.ui.LicensesScreen
import de.chc.scanner.ui.QuotaUsedUpDialog
import de.chc.scanner.ui.ScannerKontorNotice
import de.chc.scanner.ui.WorkingScreen
import de.chc.scanner.ui.PagesScreen
import de.chc.scanner.ui.QuotaCard
import de.chc.scanner.ui.ResultScreen
import de.chc.scanner.ui.StartScreen
import de.chc.verbund.KontorKontakteContract
import de.chc.verbund.ScannerHandover
import java.io.File
import java.nio.file.Files
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val RECEIPT = "TEST Holzhandel Müller GmbH\nTEST-Hauptstraße 5 · 00001 TEST-Dorf\nTel.: 0123 / 456 789\ninfo@test-holz.example\n" +
    "USt-IdNr.: DE 123 456 789\nRechnung Nr. B-TEST-77\nDatum 03.11.2026\nGesamt 119,00 €\nIBAN: DE89 3704 0044 0532 0130 00"
private const val INVOICE = "TEST Kunde Meier\nTEST-Weg 12\n54321 TEST-Stadt\nRechnungsnummer: R-TEST-0469\nRechnungsdatum: 03.11.2026\n" +
    "2 rm Buche gespalten 95,00 190,00\nGesamtbetrag 190,00 €\nGemäß § 19 UStG keine Umsatzsteuer"
private const val LIST = "Name      Straße        PLZ Ort           Telefon\nTEST Anna   TEST-Weg 3   12345 TEST-Dorf   0123 456789\n" +
    "TEST Bernd   TEST-Allee 10b   23456 TEST-Stadt   0170 1234567"

/** Scanner: start, pages, recognised text, the fields forms (the longest), the match card. TEST data only. */
abstract class ScannerLook(private val cfg: String, scale: Float) {
    @get:Rule(order = 0) val textSize = TextSize(scale)
    @get:Rule(order = 1) val rule = createMainThreadComposeRule()

    @Before fun setUp() = assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)

    private val kontor = object : de.chc.scanner.core.Matching {
        override suspend fun match(q: KontorKontakteContract.Query) = listOf(KontorKontakteContract.Candidate(
            7, "10007", "TEST Holzhandel Müller GmbH", "TEST-Altweg 1, 00001 TEST-Dorf", "Lieferant", 100, listOf("USt-IdNr./Steuernummer stimmt überein"),
            listOf(KontorKontakteContract.Difference("ADDRESS", "Adresse", "TEST-Altweg 1, 00001 TEST-Dorf", "TEST-Hauptstraße 5, 00001 TEST-Dorf"),
                KontorKontakteContract.Difference("PHONE", "Telefon", "", "0123 / 456 789"),
                KontorKontakteContract.Difference("IBAN", "IBAN", "", "DE89370400440532013000"))))
        override suspend fun supplement(s: KontorKontakteContract.Supplement) =
            KontorKontakteContract.Answer(KontorKontakteContract.Candidate(s.id, name = "x"))
    }

    private fun show(content: @Composable () -> Unit) { rule.setContent { RechnungTheme { content() } }; rule.waitForIdle() }
    private fun look(name: String, go: () -> Unit) = rule.look(cfg, name, go)
    private fun match() {
        show { FieldsScreen(RECEIPT, 1, false, null, ScannerHandover.Art.BELEG, null, true, {}, {}, matching = kontor) }
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Das ist es").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun s01() = look("01_start") {
        val dir = File(Files.createTempDirectory("scan").toFile(), "1766052000000").apply { mkdirs() }
        show {
            StartScreen(listOf(dir to 3), {}, {}, {}, {}) {
                QuotaCard(de.chc.scanner.core.Quota.fresh(java.time.LocalDate.of(2026, 12, 18)).take(1), null, true, true, true, {}, {},
                    today = java.time.LocalDate.of(2026, 12, 18))
            }
        }
    }
    @Test fun s02() = look("02_seiten") {
        val pages = (1..2).map { File.createTempFile("seite$it", ".jpg") }
        show { PagesScreen(pages, de.chc.scanner.ui.Kind.DOKUMENT, {}, {}, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun s03() = look("03_ergebnis") {
        val texts = listOf(PageText("Rechnung R-TEST-0469\nTEST Kunde\nGesamt 120,00 EUR", 88), PageText("TEST hanschrft", 37))
        show { ResultScreen(texts, de.chc.scanner.ui.Kind.DOKUMENT, 412, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun s04() = look("04_felder_rechnung") { show { FieldsScreen(INVOICE, 1, false, null, ScannerHandover.Art.RECHNUNG_ALT, null, false, {}, {}) } }
    @Test fun s05() = look("05_felder_liste") { show { FieldsScreen(LIST, 1, false, null, ScannerHandover.Art.KUNDEN, null, true, {}, {}) } }
    @Test fun s06() = look("06_passt_zu") { match() }
    @Test fun s07() = look("07_ergaenzen") { match(); rule.onNodeWithText("Das ist es").performScrollTo().performClick(); rule.waitForIdle() }

    // The dialogs and pages the first walk left out (H3).
    @Test fun s20() = look("20_lizenzen") { show { LicensesScreen("TEST Lizenztext, Apache License 2.0", {}) } }
    @Test fun s21() = look("21_wird_gelesen") { show { WorkingScreen(1, 3) } }
    @Test fun s22() = look("22_dialog_aufgebraucht") { show { QuotaUsedUpDialog(java.time.LocalDate.of(2026, 12, 18)) {} } }
    @Test fun s23() = look("23_dialog_scan_loeschen") {
        show { ResultScreen(listOf(PageText("TEST Rechnung", 88)), de.chc.scanner.ui.Kind.DOKUMENT, 412, {}, {}, {}, {}, {}, {}) }
        rule.onAllNodes(hasContentDescription("löschen", substring = true, ignoreCase = true)).onFirst().performClick()
    }
    @Test fun s24() = look("24_ergebnis_liste_leer") {
        show { ResultScreen(listOf(PageText("", 0)), de.chc.scanner.ui.Kind.LISTE, 412, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun s25() = look("25_ohne_kontor") { show { androidx.compose.foundation.layout.Column { ScannerKontorNotice() } } }
    @Test fun s26() = look("26_start_leer") { show { StartScreen(emptyList(), {}, {}, {}, {}) {} } }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ScannerLookPhone100Test : ScannerLook("phone_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ScannerLookPhone150Test : ScannerLook("phone_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ScannerLookPhone200Test : ScannerLook("phone_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ScannerLookTablet100Test : ScannerLook("tablet_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ScannerLookTablet150Test : ScannerLook("tablet_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ScannerLookTablet200Test : ScannerLook("tablet_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ScannerLookPage100Test : ScannerLook("page_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ScannerLookPage150Test : ScannerLook("page_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ScannerLookPage200Test : ScannerLook("page_200", 2f)

// H3: the text size 1.3 and dark colours, for all screens above.
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PAGE_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET_DARK = "w1333dp-h800dp-land-night-hdpi"

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ScannerLookPhone130Test : ScannerLook("phone_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ScannerLookTablet130Test : ScannerLook("tablet_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ScannerLookPage130Test : ScannerLook("page_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class ScannerLookPhoneDark100Test : ScannerLook("phone_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class ScannerLookPhoneDark200Test : ScannerLook("phone_dark_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE_DARK)
class ScannerLookPageDark100Test : ScannerLook("page_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET_DARK)
class ScannerLookTabletDark100Test : ScannerLook("tablet_dark_100", 1f)
