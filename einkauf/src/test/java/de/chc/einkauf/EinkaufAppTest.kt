package de.chc.einkauf

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.onLast
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Einkauf stage 1, first screens (Lieferanten, Artikel & Bezugsquellen) against a Kontor stand-in. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufAppTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()
    private lateinit var app: EinkaufApp

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    private fun start() { rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle() }
    /** Euro amounts carry a non-breaking space before „€“. */
    private fun t(s: String) = rule.onNodeWithText(s.replace(" €", "\u00A0€"))
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))

    @Test fun newArticleSaysWhatIsMissing() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Neuer Artikel", useUnmergedTree = true).performClick(); rule.waitForIdle()
        val before = fake.articles.size
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Bezeichnung").assertExists()
        field("Bezeichnung").assertIsFocused()
        assertEquals(before, fake.articles.size)
    }

    @Test fun suppliersListShowsWhatMattersForOrdering() {
        start()
        rule.onNodeWithText("TEST Sägewerk").assertExists()
        t("Ihre Kundennr.: TEST-KD-4711 · Lieferzeit 3 Tage · ab 150,00 €").assertExists()
        rule.onNodeWithText("TEST Ölhandel").assertExists()
    }

    @Test fun newSupplierIsSavedInKontor() {
        start()
        rule.onNodeWithText("Neuer Lieferant", useUnmergedTree = true).performClick(); rule.waitForIdle()
        // A name is all it needs: the grey button says so, and a tap goes to the field.
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Name").assertExists()
        field("Name").assertIsFocused()
        assertTrue(fake.suppliers.none { it.name.isBlank() })
        field("Name").performTextInput("TEST Kaffeerösterei")
        field("Lieferzeit").performScrollTo().performTextInput("2")
        field("Ansprechpartner").performScrollTo().performTextInput("TEST Frau Muster")
        field("Lieferbedingungen").performScrollTo().performTextInput("frei Haus")
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        val s = fake.suppliers.first { it.name == "TEST Kaffeerösterei" }
        assertEquals(2, s.details?.deliveryDays)
        assertEquals("TEST Frau Muster", s.details?.contactPerson); assertEquals("frei Haus", s.details?.deliveryTerms)
        rule.onNodeWithText("TEST Kaffeerösterei").assertExists() // back on the list, read again
    }

    @Test fun customerBecomesSupplierWithoutADuplicate() {
        start()
        rule.onNodeWithText("Kunden auch als Lieferant führen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kunde Holzbau, TEST-Dorf").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kunde als Lieferant").assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals("BEIDES", fake.suppliers.first { it.id == 21L }.role)
        assertEquals(1, fake.suppliers.count { it.name == "TEST Kunde Holzbau" })
    }

    @Test fun articleComparesSourcesAndShowsTheMargin() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        t("Einkauf 62,50 € je Festmeter bei TEST Sägewerk").assertExists()
        t("Verkauf 95,00 € · Spanne 32,50 € (34 %)").assertExists()
        rule.onNodeWithText("TEST Brennholz Sack").assertDoesNotExist() // sold only, no source
        rule.onNodeWithText("TEST Rundholz Buche").performClick(); rule.waitForIdle()
        t("Spanne mit der bevorzugten Quelle: 32,50 € (34 %)").assertExists()
        rule.onNodeWithText("günstigste", substring = true).assertExists() // TEST Ölhandel at 60,00
        rule.onNodeWithText("bevorzugt · Art.-Nr. RH-01 · Lieferzeit 3 Tage · Preis vom 1.12.2026").assertExists()
        t("Zuletzt bezahlt: 61,00 € am 20.11.2026").assertExists()
    }

    @Test fun packPriceIsComparedPerUnit() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kettenöl").performClick(); rule.waitForIdle()
        t("18,90 € je Kanister à 5 Liter").assertExists()
    }

    @Test fun newSourceBecomesPreferredAndSetsThePurchasePrice() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Rundholz Buche").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bezugsquelle hinzufügen").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Lieferant, Einkaufspreis").assertExists()
        rule.onNodeWithText("Lieferant *").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText("TEST Ölhandel").onLast().performClick(); rule.waitForIdle()
        field("Einkaufspreis").performTextInput("58,40")
        rule.onNodeWithText("Bevorzugte Bezugsquelle").performScrollTo().performClick() // the whole row toggles
        rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val art = fake.articles.first { it.id == 31L }
        val src = art.sources.first { it.purchasePriceNet == "58.40" }
        assertEquals(12L, src.supplierId); assertTrue(src.preferred)
        assertEquals(1, art.sources.count { it.preferred }); assertEquals("58.40", art.purchasePriceNet)
        t("Spanne mit der bevorzugten Quelle: 36,60 € (39 %)").assertExists() // back on the article, read again
    }

    @Test fun firstSourceIsPreferredByDefault() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Neuer Artikel", useUnmergedTree = true).performClick(); rule.waitForIdle()
        field("Bezeichnung").performTextInput("TEST Kaffee")
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bezugsquelle hinzufügen").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Lieferant *").performClick(); rule.waitForIdle()
        rule.onAllNodesWithText("TEST Sägewerk").onLast().performClick(); rule.waitForIdle()
        field("Einkaufspreis").performTextInput("7,99")
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val a = fake.articles.first { it.name == "TEST Kaffee" }
        assertTrue(a.sources.single().preferred); assertEquals("7.99", a.purchasePriceNet)
    }

    @Test fun newBoughtOnlyArticle() {
        start()
        rule.onNodeWithText("Artikel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Neuer Artikel", useUnmergedTree = true).performClick(); rule.waitForIdle()
        field("Bezeichnung").performTextInput("TEST Kaffee")
        field("Einheit").performTextClearance(); field("Einheit").performTextInput("Packung")
        rule.onNodeWithText("7 %").performClick()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val a = fake.articles.first { it.name == "TEST Kaffee" }
        assertEquals("Packung", a.unit); assertEquals("REDUCED", a.taxRate); assertEquals("EINKAUF", a.use)
        rule.onNodeWithText("Noch keine Bezugsquelle. Wo kaufen Sie diesen Artikel?").assertExists() // opens the new article
    }

    @Test fun kontorNotAnsweringIsSaidCalmly() {
        fake.answering = false
        app.kontor = { KontorState.MISSING }
        start()
        rule.onNodeWithText("Bitte installieren Sie Kontor", substring = true).assertExists()
        rule.onNodeWithText("erscheinen hier, sobald Kontor antwortet", substring = true).assertExists()
    }

    @Test fun appIsCalledEinkaufUndLager() {
        assertEquals("Einkauf & Lager", app.getString(R.string.app_name))
        start()
        rule.onNodeWithText("Einkauf & Lager").assertExists()
    }

    @Test fun licenceListNamesFontsAndLibraries() {
        val t = app.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() }
        listOf("SIL OPEN FONT LICENSE", "Apache License", "DM Sans", "Titan One", "Einkauf & Lager verwendet").forEach { assertTrue(it, t.contains(it, ignoreCase = true)) }
    }
}
