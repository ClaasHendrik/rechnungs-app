package de.chc.rechnung.guide

import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phone: four entries plus "Mehr"; the sheet reaches Optionen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PhoneNavUiTest : GuideHarness() {

    @Test
    fun moreSheetReachesTheRemainingTabs() {
        seedBase()
        startApp()
        waitFor(hasText("Mehr") and isSelectable())
        for (shown in listOf("Home", "Rechnungen", "Kunden", "Aufträge")) assertTrue(shown, compose.onAllNodes(hasText(shown) and isSelectable()).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodes(hasText("Optionen") and isSelectable()).fetchSemanticsNodes().isEmpty())

        tap(rail("Mehr"))
        waitForText("Optionen")
        shot("PHONE_01_mehr", null, text("Optionen"))
        assertTrue(compose.onAllNodes(hasText("Angebote")).fetchSemanticsNodes().isNotEmpty())
        tap(text("Optionen"))
        waitForText("Angebote")
        waitFor(hasText("Angebot gültig (Tage)"))
    }
}
