package de.chc.rechnung.look

import android.graphics.BitmapFactory
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * C6, findings 4–6 of the look check (23.12.2026): at twice the text size on a 360 dp phone, dates lost their day,
 * prices were cut (a comma looked like a dot) and the long save buttons lost the end of their label.
 * A tall window, so that the whole form is drawn and measured.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h3200dp-xhdpi")
class LargeTextValuesTest : GuideHarness() {

    @Before fun largeText() = RuntimeEnvironment.setFontScale(2f)

    @Test fun datesAndSaveButtonsOfADraftAreWhole() {
        seedBase()
        runBlocking { GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA), qty = 2.0) }
        startApp()
        goTo("Rechnungen")
        val row = hasText(GuideSeed.TEST_MARIA.name, substring = true) and hasClickAction()
        waitFor(row, 20_000)
        tap(compose.onAllNodes(row)[0])
        val cut = cutOnScreen(hasText("Positionen", substring = true))
        val date = Regex("""\d{2}\.\d{2}\.\d{4}""")
        assertEquals(emptyList<String>(), cut.filter { date.matches(it.what) || "(noch keine Nummer)" in it.what || "(Nummer vergeben)" in it.what }.map { "${it.what}: ${it.detail}" })
    }

    @Test fun pricesOfThePriceTableAreWhole() {
        seedBase()
        startApp()
        goTo("Artikel & Leistungen")
        val cut = cutOnScreen(hasText("110,00"))
        val price = Regex("""\d+,\d{2}""")
        assertEquals(emptyList<String>(), cut.filter { price.matches(it.what) || it.what == "Abholung" || it.what == "Lieferung" }.map { "${it.what}: ${it.detail}" })
    }

    /** What the look check reports as cut, squeezed or broken on the screen showing [ready]. */
    private fun cutOnScreen(ready: SemanticsMatcher): List<LookAudit.Finding> {
        waitFor(ready, 20_000)
        Thread.sleep(400); compose.waitForIdle()
        val file = File.createTempFile("look", ".png")
        captureScreenRoboImage(file, RoborazziOptions())
        val merged = compose.onAllNodes(isRoot()).fetchSemanticsNodes().last()
        val unmerged = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().last()
        val found = LookAudit.audit(merged, unmerged, compose.density.density, BitmapFactory.decodeFile(file.absolutePath), 0, 0)
        file.delete()
        return found.filter { it.kind == "CUT" || it.kind == "BREAK" }
    }
}
