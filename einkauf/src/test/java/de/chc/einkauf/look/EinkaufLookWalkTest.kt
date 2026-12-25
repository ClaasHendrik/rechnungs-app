package de.chc.einkauf.look

import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import de.chc.einkauf.EinkaufApp
import de.chc.einkauf.EinkaufRoot
import de.chc.einkauf.FakeEinkaufSource
import de.chc.einkauf.KontorState
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Einkauf & Lager: the area lists, the forms behind them, a new order (the longest form). TEST data only. */
abstract class EinkaufLook(private val cfg: String, scale: Float) {
    @get:Rule(order = 0) val textSize = TextSize(scale)
    @get:Rule(order = 1) val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = FakeEinkaufSource()
        de.chc.verbund.KontorConnection.retry() // forget „no answer“ of an earlier step, it is kept for the whole process
        app.kontor = { KontorState.CONNECTED }
    }

    private fun tap(text: String, last: Boolean = false) = rule.tapAnywhere(text.replace(" €", "\u00A0€"), last = last)
    private fun start(area: String? = null) {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        if (area != null) tap(area)
    }
    private fun look(name: String, go: () -> Unit) = rule.look(cfg, name, go)

    @Test fun s01() = look("01_lieferanten") { start() }
    @Test fun s02() = look("02_lieferant") { start(); tap("TEST Sägewerk") }
    @Test fun s03() = look("03_lieferant_neu") { start(); tap("Neuer Lieferant") }
    @Test fun s04() = look("04_artikel") { start("Artikel") }
    @Test fun s05() = look("05_artikel") { start("Artikel"); tap("TEST Rundholz Buche") }
    @Test fun s06() = look("06_bezugsquelle") { start("Artikel"); tap("TEST Rundholz Buche"); tap("Bezugsquelle hinzufügen") }
    @Test fun s07() = look("07_bestellungen") { start("Bestellungen") }
    @Test fun s08() = look("08_bestellung") { start("Bestellungen"); tap("B-2026-001") }
    @Test fun s09() = look("09_bestellung_neu") {
        start("Bestellungen"); tap("Neue Bestellung"); tap("Lieferant *"); tap("TEST Sägewerk", last = true)
        tap("Artikel hinzufügen"); tap("TEST Rundholz Buche · 62,50 € je Festmeter")
    }
    @Test fun s10() = look("10_rechnungen") { start("Rechnungen") }
    @Test fun s11() = look("11_rechnung_aufteilen") { start("Rechnungen"); tap("TEST Ölhandel") }
    @Test fun s12() = look("12_lager") { start("Lager") }
    @Test fun s13() = look("13_bestand") { start("Lager"); tap("TEST Rundholz Buche") }

    // The dialogs and pages the first walk left out (H3).
    @Test fun s20() = look("20_lizenzen") { start(); tap("Open-Source-Lizenzen") }
    @Test fun s21() = look("21_dialog_kunde_waehlen") { start(); tap("Kunden auch als Lieferant führen") }
    @Test fun s22() = look("22_dialog_artikel_hinzufuegen") {
        start("Bestellungen"); tap("Neue Bestellung"); tap("Lieferant *"); tap("TEST Sägewerk", last = true); tap("Artikel hinzufügen")
    }
    @Test fun s23() = look("23_dialog_bestellung_stornieren") { start("Bestellungen"); tap("B-2026-001"); tap("Bestellung stornieren") }
    @Test fun s24() = look("24_ware_ist_da") { start("Bestellungen"); tap("B-2026-001"); rule.tapAnywhere("Ware ist da", part = true) }
    @Test fun s25() = look("25_dialog_bezugsquelle_entfernen") {
        start("Artikel"); tap("TEST Rundholz Buche"); rule.tapAnywhere("TEST Sägewerk", part = true, last = true); tap("Bezugsquelle entfernen")
    }
    @Test fun s26() = look("26_keine_antwort") { app().source = FakeEinkaufSource(answering = false); start() }
    @Test fun s27() = look("27_ohne_kontor") { app().kontor = { KontorState.MISSING }; start() }
    @Test fun s28() = look("28_leer_lieferanten") { empty(); start() }
    @Test fun s29() = look("29_leer_bestellungen") { empty(); start("Bestellungen") }
    @Test fun s30() = look("30_leer_rechnungen") { empty(); start("Rechnungen") }

    private fun app(): EinkaufApp = ApplicationProvider.getApplicationContext()
    private fun empty() { app().source = FakeEinkaufSource().apply { suppliers.clear(); articles.clear(); orders.clear(); invoices.clear(); movements.clear(); items.clear() } }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class EinkaufLookPhone100Test : EinkaufLook("phone_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class EinkaufLookPhone150Test : EinkaufLook("phone_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class EinkaufLookPhone200Test : EinkaufLook("phone_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class EinkaufLookTablet100Test : EinkaufLook("tablet_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class EinkaufLookTablet150Test : EinkaufLook("tablet_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class EinkaufLookTablet200Test : EinkaufLook("tablet_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class EinkaufLookPage100Test : EinkaufLook("page_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class EinkaufLookPage150Test : EinkaufLook("page_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class EinkaufLookPage200Test : EinkaufLook("page_200", 2f)

// H3: the text size 1.3 and dark colours, for all screens above.
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PAGE_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET_DARK = "w1333dp-h800dp-land-night-hdpi"

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class EinkaufLookPhone130Test : EinkaufLook("phone_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class EinkaufLookTablet130Test : EinkaufLook("tablet_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class EinkaufLookPage130Test : EinkaufLook("page_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class EinkaufLookPhoneDark100Test : EinkaufLook("phone_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class EinkaufLookPhoneDark200Test : EinkaufLook("phone_dark_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE_DARK)
class EinkaufLookPageDark100Test : EinkaufLook("page_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET_DARK)
class EinkaufLookTabletDark100Test : EinkaufLook("tablet_dark_100", 1f)
