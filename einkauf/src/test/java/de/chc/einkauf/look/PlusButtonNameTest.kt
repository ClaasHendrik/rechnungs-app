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

/** Look finding 4: a screen reader can say what each „+“ button does. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class PlusButtonNameTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = FakeEinkaufSource()
        app.kontor = { KontorState.CONNECTED }
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
    }

    private fun tap(text: String, last: Boolean = false) = rule.tapAnywhere(text.replace(" €", "\u00A0€"), last = last)

    private fun named(label: String) = rule.onAllNodes(hasContentDescription(label) and hasClickAction()).fetchSemanticsNodes().size

    @Test fun suppliers() = assertEquals(1, named("Neuer Lieferant"))
    @Test fun articles() { tap("Artikel"); assertEquals(1, named("Neuer Artikel")) }
    @Test fun orders() { tap("Bestellungen"); assertEquals(1, named("Neue Bestellung")) }
    @Test fun stock() { tap("Lager"); assertEquals(1, named("Artikel hinzufügen")) }
}
