package de.chc.scanner.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.*
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.core.PageText
import de.chc.scanner.ui.FieldsScreen
import de.chc.scanner.ui.PagesScreen
import de.chc.scanner.ui.QuotaCard
import de.chc.scanner.ui.ResultScreen
import de.chc.scanner.ui.StartScreen
import de.chc.verbund.KontorKontakteContract
import de.chc.verbund.ScannerHandover
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 2: the labels of the big Scanner buttons are complete at large text. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ButtonLabelFitTest {
    @get:Rule val rule = createMainThreadComposeRule()

    private fun cut(label: String, content: @Composable () -> Unit): List<String> {
        rule.setContent { RechnungTheme { content() } }; rule.waitForIdle()
        return rule.findings().filter { it.kind == "CUT" && it.what == label }.map { it.what }
    }

    @Config(fontScale = 1.5f) @Test fun pickFiles() =
        assertEquals(emptyList<String>(), cut("Foto oder PDF auswählen") { StartScreen(emptyList(), {}, {}, {}, {}) {} })

    @Config(fontScale = 1.5f) @Test fun readText() {
        val pages = (1..2).map { File.createTempFile("seite$it", ".jpg") }
        assertEquals(emptyList<String>(), cut("Text lesen und PDF erstellen") { PagesScreen(pages, de.chc.scanner.ui.Kind.DOKUMENT, {}, {}, {}, {}, {}, {}, {}, {}) })
    }
}
