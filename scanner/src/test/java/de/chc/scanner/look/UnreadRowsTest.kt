package de.chc.scanner.look

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.FieldsScreen
import de.chc.verbund.ScannerHandover.Art
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A read list: no row is left out without a word. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class UnreadRowsTest {
    @get:Rule val rule = createMainThreadComposeRule()

    private val list = "Name  Straße  PLZ  Ort  Telefon\nTEST Anna  TEST-Weg 3  12345  TEST-Dorf  0123 456789\n" +
        "TEST Kurz  TEST-Weg 4\nTEST Bernd  TEST-Allee 10b  23456  TEST-Stadt  0170 1234567"

    private fun show(text: String) = rule.setContent { RechnungTheme { FieldsScreen(text, 1, false, null, Art.KUNDEN, null, false, {}, {}) } }

    @Test fun shortRowIsCounted() {
        show(list)
        rule.onNodeWithText("3 Kunden werden übernommen.").assertExists()
        rule.onAllNodesWithText("nicht erkannt", substring = true).assertCountEquals(0)
    }

    @Test fun unreadRowIsNamed() {
        show("TEST Kundenliste\n$list")
        rule.onNodeWithText("3 Kunden werden übernommen.").assertExists()
        rule.onNodeWithText("1 Zeile nicht erkannt: „TEST Kundenliste“").performScrollTo().assertExists()
    }

    @Test fun severalUnreadRows() {
        show((1..5).joinToString("") { "TEST Zeile $it\n" } + list +
            (1..4).joinToString("") { "\nTEST Kunde $it  TEST-Weg $it  12345  TEST-Dorf  0123 45678$it" })
        rule.onNodeWithText("5 Zeilen nicht erkannt: „TEST Zeile 1“, „TEST Zeile 2“, „TEST Zeile 3“ und 2 weitere").performScrollTo().assertExists()
    }
}
