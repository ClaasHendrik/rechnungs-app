package de.chc.rechnung.look

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val PHONE_PAGE = "w360dp-h3200dp-xhdpi" // a very tall phone, so the whole form is drawn and measured
private const val TABLET = "w1333dp-h800dp-land-hdpi"

/**
 * Look finding 12, „Zeit erfassen“ in Kontor: no label or value of the time, name and rate fields is broken or cut, and at normal
 * text size the fields stand side by side. The same check for the Zeiten app: `TimeEntryLabelsTest` in :zeiten.
 * With LOOK_AUDIT=1 it also writes pictures to build/look/zeit_erfassen/. TEST data only.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_PAGE)
class TimeEntryLabelsTest : GuideHarness() {
    override val zeitenModule = true

    private val labels = listOf("Von", "Bis", "Pause Min.", "Stundensatz netto *", "MwSt.", "Name hinzufügen")
    private fun input(label: String) = compose.onNode(hasText(label) and hasSetTextAction())
    private fun box(label: String) = input(label).fetchSemanticsNode().let { it.positionInRoot to it.size }

    private fun bad(texts: List<String>): List<String> {
        compose.waitForIdle()
        val merged = compose.onAllNodes(isRoot()).fetchSemanticsNodes().last()
        val unmerged = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().last()
        return LookAudit.audit(merged, unmerged, compose.density.density, null, 0, 0)
            .filter { (it.kind == "BREAK" || it.kind == "CUT") && it.what in texts }.map { "${it.kind} ${it.what}: ${it.detail}" }
    }

    private fun picture(name: String) {
        if (System.getenv("LOOK_AUDIT") == "1") captureScreenRoboImage(File("build/look/zeit_erfassen/$name.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    private fun check(name: String, scale: Float, sideBySide: Boolean? = null) {
        RuntimeEnvironment.setFontScale(scale)
        seedBase()
        startApp()
        goTo("Zeiten & Projekte")
        val open = hasContentDescription("Zeit erfassen") and hasClickAction()
        waitFor(open)
        tap(compose.onNode(open))
        waitFor(hasText("Stundensatz netto *"))
        picture("${name}_leer")
        val empty = bad(labels)
        val times = labels.take(3).map { box(it) }
        val person = box("Name hinzufügen")
        val add = hasText("Hinzufügen") and hasClickAction()
        val button = compose.onNode(add).fetchSemanticsNode().let { it.positionInRoot to it.size }

        val values = mapOf("Von" to "07:30", "Bis" to "16:00", "Pause Min." to "120", "Stundensatz netto *" to "145,00")
        values.forEach { (label, value) -> input(label).apply { performScrollTo(); performTextReplacement(value) } }
        val filled = bad(labels + values.values)
        picture("${name}_voll")

        assertEquals("empty form", emptyList<String>(), empty)
        assertEquals("filled form", emptyList<String>(), filled)
        if (sideBySide != null) {
            assertEquals("Von, Bis and Pause in one line", sideBySide, times.map { it.first.y }.distinct().size == 1)
            if (sideBySide) assertTrue("equal parts: $times", times.maxOf { it.second.width } - times.minOf { it.second.width } <= 1)
            else assertEquals("same left edge: $times", 1, times.map { it.first.x to it.second.width }.distinct().size)
            if (sideBySide) assertTrue("button beside the name: $person $button", button.first.x >= person.first.x + person.second.width && button.first.y < person.first.y + person.second.height)
            else assertTrue("button below the name: $person $button", button.first.y >= person.first.y + person.second.height)
        }

        // The button still adds the typed person, wherever it stands.
        input("Name hinzufügen").apply { performScrollTo(); performTextReplacement("TEST Carla") }
        compose.onNode(add).performScrollTo().assertIsEnabled().performClick()
        val chip = hasText("TEST Carla") and hasClickAction() and !hasSetTextAction()
        compose.waitUntil("„TEST Carla“ stands there as a person", 30_000) { compose.onAllNodes(chip).fetchSemanticsNodes().size == 1 }
    }

    @Test fun phone100() = check("phone_100", 1f, sideBySide = true)
    @Test fun phone150() = check("phone_150", 1.5f)
    @Test fun phone200() = check("phone_200", 2f, sideBySide = false)
    @Config(qualifiers = TABLET) @Test fun tablet100() = check("tablet_100", 1f, sideBySide = true)
    @Config(qualifiers = TABLET) @Test fun tablet150() = check("tablet_150", 1.5f)
    @Config(qualifiers = TABLET) @Test fun tablet200() = check("tablet_200", 2f)
}
