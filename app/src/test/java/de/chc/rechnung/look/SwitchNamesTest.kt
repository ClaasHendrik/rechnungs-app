package de.chc.rechnung.look

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.ui.screens.ConsentScreen
import de.chc.rechnung.ui.screens.DatevSettingsScreen
import de.chc.rechnung.ui.screens.SettingsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every switch, tick box and choice has a name for TalkBack; where a tap on the text switches and where it must not. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
class SwitchNamesTest : GuideHarness() {
    private val control = isToggleable() or isSelectable()

    private fun names() = compose.onAllNodes(control).fetchSemanticsNodes().map { n ->
        (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
    }
    private fun assertAllNamed(atLeast: Int) {
        compose.waitForIdle()
        assertTrue("${names()}", names().size >= atLeast)
        assertEquals("without a name, of ${names()}", 0, names().count { it.isBlank() })
    }
    /** The state of the switch or tick box named [name]. */
    private fun on(name: String) = compose.onNode(isToggleable() and named(name)).fetchSemanticsNode().config[SemanticsProperties.ToggleableState].name == "On"
    private fun named(name: String): SemanticsMatcher = hasText(name) or hasContentDescription(name)
    /** A tap where the text stands, whatever is there. */
    private fun tapText(name: String) { compose.onNode(hasText(name), useUnmergedTree = true).performScrollTo().performClick(); compose.waitForIdle() }

    private val small = "Kleinunternehmer (§19 UStG)"
    private val inclusive = "Preise inklusive Umsatzsteuer eingeben"
    private val end = "Endpreise (brutto) auf der Rechnung"

    private fun settings() { seedBase(); compose.setContent { RechnungTheme { SettingsScreen(onBack = {}) } }; waitFor(hasText(small)) }

    @Test fun settingsAreNamed() {
        settings()
        if (!on(small)) compose.onNode(isToggleable() and named(small)).performScrollTo().performClick()
        assertAllNamed(5)
        compose.onNode(isToggleable() and named(small)).performScrollTo().performClick()
        assertAllNamed(7)
    }

    @Test fun theWholeRowSwitches() {
        settings()
        for (name in listOf("Rechnungen als E-Rechnung (ZUGFeRD) ausgeben", "Abschlags- und Schlussrechnungen verwenden")) {
            val before = on(name)
            tapText(name)
            assertEquals(name, !before, on(name))
            tapText(name)
            assertEquals(name, before, on(name))
        }
    }

    /** Tax: only the switch itself, as ever. */
    @Test fun aTapOnTheTextDoesNotChangeTheTax() {
        settings()
        if (on(small)) compose.onNode(isToggleable() and named(small)).performScrollTo().performClick()
        for (name in listOf(small, inclusive, end)) { val before = on(name); tapText(name); assertEquals(name, before, on(name)) }
    }

    @Test fun datevChoicesAreNamed() {
        seedBase()
        compose.setContent { RechnungTheme { DatevSettingsScreen(onBack = {}) } }
        waitFor(hasText("Kontenrahmen"))
        assertAllNamed(5)
    }

    @Test fun consentsAreNamedAndEachTapIsOne() {
        seedBase(consent = false)
        compose.setContent { RechnungTheme { ConsentScreen(onAccepted = {}) } }
        waitFor(hasText(LegalTexts.CONFIRM_BUSINESS))
        assertAllNamed(3)
        tapText(LegalTexts.CONFIRM_TERMS)
        assertEquals(listOf(false, true, false), listOf(LegalTexts.CONFIRM_BUSINESS, LegalTexts.CONFIRM_TERMS, LegalTexts.CONFIRM_RESPONSIBILITY).map(::on))
    }
}
