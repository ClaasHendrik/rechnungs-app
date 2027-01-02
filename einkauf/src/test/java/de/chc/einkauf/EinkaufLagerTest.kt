package de.chc.einkauf

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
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

/** Lager: stock list, movements, correction to a counted quantity, keep-stock switch, reorder → new order. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufLagerTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<EinkaufApp>()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun startOnLager() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        rule.onNodeWithText("Lager").performClick(); rule.waitForIdle()
    }

    @Test fun stockListWithCalmReorderCard() {
        startOnLager()
        rule.onNodeWithText("1 Artikel ist unter dem Mindestbestand.").assertExists()
        rule.onNodeWithText("Bestand: 7 Festmeter · mindestens 10 Festmeter").assertExists()
        rule.onNodeWithText("Unter dem Mindestbestand").assertExists()
        rule.onNodeWithText("Bestand: 10 Liter · mindestens 2 Liter").assertExists()
        rule.onNodeWithText("TEST Brennholz Sack").assertDoesNotExist() // no stock kept for it
    }

    @Test fun movementsAndCorrectionToCountedQuantity() {
        startOnLager()
        rule.onNodeWithText("TEST Rundholz Buche").performClick(); rule.waitForIdle()
        rule.onNodeWithText("7 Festmeter").assertExists()
        rule.onNodeWithText("Auftrag AU-2026-012").assertExists()
        rule.onNodeWithText("−5 Festmeter").assertExists()
        rule.onNodeWithText("Bestellung B-2026-001").assertExists()
        rule.onNodeWithText("+12 Festmeter").assertExists()
        rule.onNodeWithText("Bestand korrigieren").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Laut Kontor: 7 Festmeter").assertExists()
        field("Tatsächlich vorhanden").performTextInput("9")
        rule.onNodeWithText("Gezählt").assertExists() // the usual reason is filled in (Kontor needs one)
        field("Grund").performTextClearance()
        val booked = fake.movements.size
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Grund").assertExists()
        assertEquals(booked, fake.movements.size)
        field("Grund").performTextInput("gezählt")
        rule.onNodeWithText("Kontor bucht +2 Festmeter als Korrektur.").assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        val m = fake.movements.last()
        assertEquals("KORREKTUR", m.kind); assertEquals("2", m.quantity); assertEquals("gezählt", m.note)
        // Back on the article page with the new stock and the correction listed.
        rule.onNodeWithText("9 Festmeter").assertExists()
        rule.onNodeWithText("+2 Festmeter").assertExists()
    }

    @Test fun keepStockForAnotherArticle() {
        startOnLager()
        rule.onNodeWithText("Artikel hinzufügen", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Rundholz Buche").assertDoesNotExist() // already kept
        rule.onNodeWithText("TEST Brennholz Sack").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bestand korrigieren").assertDoesNotExist()
        rule.onNodeWithText("Bestand führen").performClick(); rule.waitForIdle()
        field("Mindestbestand").performTextInput("50")
        rule.onNodeWithText("Übernehmen").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(FakeEinkaufSource.Item(true, "50", java.time.LocalDate.now().toString()), fake.items[33L])
        assertTrue(fake.calls.contains("setTracked"))
        rule.onNodeWithText("Bestand korrigieren").assertExists()
        rule.onNodeWithText("Übernehmen").assertDoesNotExist()
    }

    @Test fun reorderCreatesOrderPerSupplier() {
        fake.items[32L] = FakeEinkaufSource.Item(true, "15", "2026-12-01") // Kettenöl: 10 of 15 Liter → 1 Kanister à 5
        startOnLager()
        rule.onNodeWithText("2 Artikel sind unter dem Mindestbestand.").assertExists()
        rule.onNodeWithText("Nachbestellen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kettenöl: fehlen 5 Liter → 1 Kanister").assertExists()
        rule.onNodeWithText("TEST Rundholz Buche: fehlen 3 Festmeter").assertExists()
        rule.onNodeWithText("TEST Sägewerk").assertExists()
        // First card = Sägewerk (Rundholz' preferred source).
        rule.onAllNodes(hasText("Bestellung anlegen"))[0].performClick(); rule.waitForIdle()
        rule.onNodeWithText("Erhält die Nummer B-2026-003").assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        val o = fake.orders.first { it.number == "B-2026-003" }
        assertEquals(11L, o.supplierId)
        assertEquals(1, o.lines.size)
        with(o.lines[0]) { assertEquals(31L, productId); assertEquals("3", quantity); assertEquals("62.50", unitPriceNet); assertEquals("RH-01", supplierItemNumber) }
        rule.onNodeWithText("Ware ist da").assertExists() // opens the new order
    }

    @Test fun kettenoelOrderedInPacks() {
        fake.items[31L] = FakeEinkaufSource.Item(true, null, "2026-12-01")
        fake.items[32L] = FakeEinkaufSource.Item(true, "15", "2026-12-01")
        startOnLager()
        rule.onNodeWithText("Nachbestellen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bestellung anlegen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val l = fake.orders.first { it.number == "B-2026-003" }.lines.single()
        assertEquals("1", l.quantity); assertEquals("Kanister", l.unit); assertEquals("18.90", l.unitPriceNet)
    }

    @Test fun kontorNotAnswering() {
        fake.answering = false
        startOnLager()
        rule.onNodeWithText("Ihr Lagerbestand erscheint hier, sobald Kontor antwortet.").assertExists()
    }
}
