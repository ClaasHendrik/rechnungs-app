package de.chc.einkauf

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.einkauf.ui.LineForm
import de.chc.einkauf.ui.linesToPutBack
import de.chc.einkauf.ui.putBack
import de.chc.einkauf.ui.putBackMessage
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorEinkaufContract as C
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Einkauf: Bestellungen (list, new order prefilled from sources, goods received, cancel/reopen). TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufOrdersTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<EinkaufApp>()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    private fun t(s: String) = rule.onNodeWithText(s.replace(" €", "\u00A0€"))
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun startOnOrders() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        rule.onNodeWithText("Bestellungen").performClick(); rule.waitForIdle()
    }

    @Test fun openOrdersFirst() {
        startOnOrders()
        rule.onNodeWithText("B-2026-001").assertExists()
        rule.onNodeWithText("teilweise geliefert").assertExists()
        rule.onNodeWithText("B-2026-002").assertDoesNotExist() // delivered: under „Geliefert“
        t("vom 10.12.2026 · erwartet 15.12.2026 · 1.250,00 € netto").assertExists()
        rule.onNodeWithText("Geliefert").performClick(); rule.waitForIdle()
        rule.onNodeWithText("B-2026-002").assertExists()
    }

    @Test fun newOrderFromSupplierPrefilledFromSource() {
        startOnOrders()
        rule.onNodeWithText("Neue Bestellung", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Erhält die Nummer B-2026-003").assertExists()
        val before = fake.orders.size
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Lieferant, eine Position mit Bezeichnung und Menge").assertExists()
        assertEquals(before, fake.orders.size)
        rule.onNodeWithText("Lieferant *").performClick(); rule.waitForIdle()
        rule.onAllNodesWithText("TEST Sägewerk").onLast().performClick(); rule.waitForIdle()
        // Delivery days 3 → wished-for date filled in.
        rule.onNodeWithText("Gewünscht bis", substring = true).assertExists()
        rule.onNodeWithText("Artikel hinzufügen").performScrollTo().performClick(); rule.waitForIdle()
        t("TEST Rundholz Buche · 62,50 € je Festmeter").performClick(); rule.waitForIdle()
        field("Menge").performTextClearance(); field("Menge").performTextInput("20")
        t("Mindestbestellwert 150,00 € · bisher 1.250,00 €").assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        val o = fake.orders.first { it.number == "B-2026-003" }
        assertEquals(11L, o.supplierId)
        assertEquals("20", o.lines.single().quantity); assertEquals("62.50", o.lines.single().unitPriceNet); assertEquals(31L, o.lines.single().productId)
        assertEquals("RH-01", o.lines.single().supplierItemNumber) // prefilled from the source
        rule.onNodeWithText("Status: bestellt").assertExists() // the new order opens on its own page
    }

    @Test fun goodsReceivedPartlyThenFully() {
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("geliefert: 12 von 20 Festmeter").assertExists()
        rule.onNodeWithText("Ware ist da").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ware ist da · B-2026-001").assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle() // all is suggested
        assertEquals("GELIEFERT", fake.orders.first { it.id == 41L }.status)
        rule.onNodeWithText("Status: geliefert").assertExists()
        rule.onNodeWithText("vollständig geliefert").assertExists()
    }

    @Test fun partialDeliveryKeepsTheRestOpen() {
        fake.orders.replaceAll { if (it.id == 41L) it.copy(status = "BESTELLT", lines = it.lines.map { l -> l.copy(receivedQuantity = "0") }) else it }
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ware ist da").performScrollTo().performClick(); rule.waitForIdle()
        field("Angekommen").performTextClearance(); field("Angekommen").performTextInput("8")
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Status: teilweise geliefert").assertExists()
        rule.onNodeWithText("geliefert: 8 von 20 Festmeter").assertExists()
        assertEquals("8", fake.orders.first { it.id == 41L }.lines.single().receivedQuantity)
    }

    @Test fun changingAnOrderKeepsWhatArrived() {
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bestellung ändern").performScrollTo().performClick(); rule.waitForIdle()
        field("Notiz für den Lieferanten").performScrollTo().performTextInput("TEST bitte vormittags")
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val o = fake.orders.first { it.id == 41L }
        assertEquals("TEST bitte vormittags", o.notes)
        assertEquals(listOf(51L to "12"), o.lines.map { it.id to it.receivedQuantity })
        rule.onNodeWithText("geliefert: 12 von 20 Festmeter").assertExists()
        rule.onNodeWithText("Status: teilweise geliefert").assertExists()
    }

    /** The user removes the line with goods, adds another one and saves: the line is back, the rest of the input stays. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) fun aLineWithGoodsComesBackByItself() {
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bestellung ändern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Position 1 entfernen").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Freie Position").performScrollTo().performClick(); rule.waitForIdle()
        field("Bezeichnung").performScrollTo().performTextInput("TEST Fracht")
        // Meanwhile Kontor knows more than this form: 15 have arrived.
        fake.orders.replaceAll { if (it.id == 41L) it.copy(lines = it.lines.map { l -> l.copy(receivedQuantity = "15") }) else it }
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Von „TEST Rundholz Buche“ sind schon 15 Festmeter angekommen, deshalb steht die Position wieder in der Bestellung. " +
            "Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf 15.").performScrollTo().assertExists()
        rule.onNode(hasSetTextAction() and hasText("TEST Rundholz Buche")).assertExists()
        rule.onNode(hasSetTextAction() and hasText("62,50")).assertExists()
        rule.onNode(hasSetTextAction() and hasText("TEST Fracht")).assertExists()
        captureScreenRoboImage("build/protocol-shots/safety/bestellung-position-kommt-zurueck.png")
        assertEquals("nothing saved yet", listOf("TEST Rundholz Buche"), fake.orders.first { it.id == 41L }.lines.map { it.description })
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(listOf("TEST Rundholz Buche" to "15", "TEST Fracht" to "0"), fake.orders.first { it.id == 41L }.lines.map { it.description to it.receivedQuantity })
    }

    @Test fun theMessageFitsWhatArrived() {
        fun line(id: Long, pos: Int, name: String, want: String, got: String) = C.OrderLine(id, pos, null, name, want, "Stück", "1.00", "STANDARD", got)
        val a = line(1, 0, "TEST A", "10", "10"); val b = line(2, 1, "TEST B", "5", "2.5"); val c = line(3, 2, "TEST C", "4", "0")
        val stored = C.Order(9, supplierId = 11, orderDate = "2026-12-10", lines = listOf(a, b, c))
        assertEquals("a line without goods may go", listOf(a, b), linesToPutBack(stored, stored.copy(lines = emptyList())))
        assertEquals(emptyList<C.OrderLine>(), linesToPutBack(stored, stored.copy(lines = listOf(a, b))))
        assertEquals("a cancelled order is refused for another reason", emptyList<C.OrderLine>(), linesToPutBack(stored.copy(status = "STORNIERT"), stored.copy(lines = emptyList())))
        assertEquals("Von „TEST A“ sind schon 10 Stück angekommen, deshalb steht die Position wieder in der Bestellung.", putBackMessage(listOf(a)))
        assertEquals("Aus diesen Positionen ist schon Ware angekommen, deshalb stehen sie wieder in der Bestellung: „TEST A“ (10 Stück), „TEST B“ (2,5 Stück). " +
            "Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf das, was angekommen ist.", putBackMessage(listOf(a, b)))
        // Emptied instead of removed: replaced by the stored line, in its old place, once.
        val emptied = LineForm(null, "", "5", "Stück", "1,00", "STANDARD", id = 2)
        val own = LineForm(null, "TEST neu", "1", "Stück", "", "STANDARD")
        assertEquals(listOf("TEST A", "TEST B", "TEST neu"), putBack(listOf(emptied, own), listOf(a, b)).map { it.description })
    }

    @Test fun cancelKeepsTheNumberAndCanBeReopened() {
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bestellung stornieren").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText("Bestellung stornieren").onLast().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Status: storniert").assertExists()
        rule.onNodeWithText("Wieder öffnen").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Status: teilweise geliefert").assertExists() // follows from what arrived
        assertEquals("B-2026-001", fake.orders.first { it.id == 41L }.number)
    }

    @Test fun kontorRefusalIsShownAsItIs() {
        fake.orders.replaceAll { if (it.id == 41L) it.copy(status = "BESTELLT") else it }
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        fake.orders.replaceAll { if (it.id == 41L) it.copy(status = "STORNIERT") else it } // cancelled meanwhile on another screen
        rule.onNodeWithText("Bestellung ändern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Eine stornierte Bestellung kann nicht mehr geändert werden.").performScrollTo().assertExists()
    }

    @Test fun orderPdfFromKontorGoesToTheShareSheet() {
        fake.pdfDir = java.io.File(ApplicationProvider.getApplicationContext<EinkaufApp>().cacheDir, "pdf").apply { mkdirs() }
        startOnOrders()
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Als PDF teilen").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(true, fake.calls.contains("orderPdf:41"))
        val chooser = org.robolectric.Shadows.shadowOf(rule.activity).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertEquals("application/pdf", send.type)
        @Suppress("DEPRECATION")
        val uri = send.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertEquals(true, uri.toString().endsWith("Bestellung-B-2026-001.pdf"))
    }

    @Test fun orderPdfWhenKontorDoesNotAnswer() {
        startOnOrders() // pdfDir null → no answer
        rule.onNodeWithText("B-2026-001").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Als PDF teilen").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText(de.chc.verbund.KontorEinkaufContract.NO_ANSWER).assertExists()
    }
}
