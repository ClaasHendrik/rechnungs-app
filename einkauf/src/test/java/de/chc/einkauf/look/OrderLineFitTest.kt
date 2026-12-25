package de.chc.einkauf.look

import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import de.chc.einkauf.EinkaufApp
import de.chc.einkauf.EinkaufRoot
import de.chc.einkauf.FakeEinkaufSource
import de.chc.einkauf.KontorState
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 1: unit and item name of an order line are fully readable. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class OrderLineFitTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = FakeEinkaufSource()
        app.kontor = { KontorState.CONNECTED }
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
    }

    private fun tap(text: String, last: Boolean = false) = rule.tapAnywhere(text.replace(" €", "\u00A0€"), last = last)

    private fun cutValues(scale: Float): List<String> {
        tap("Bestellungen"); tap("Neue Bestellung"); tap("Lieferant *"); tap("TEST Sägewerk", last = true)
        tap("Artikel hinzufügen"); tap("TEST Rundholz Buche · 62,50 € je Festmeter")
        return rule.findings().filter { it.kind == "CUT" && (it.what == "Festmeter" || it.what == "TEST Rundholz Buche") }.map { it.what }
    }

    @Test fun atNormalSize() = assertEquals(emptyList<String>(), cutValues(1f))

    @Config(fontScale = 2f) @Test fun atDoubleSize() = assertEquals(emptyList<String>(), cutValues(2f))
}
