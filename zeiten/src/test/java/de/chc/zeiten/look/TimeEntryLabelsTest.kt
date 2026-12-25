package de.chc.zeiten.look

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.verbund.KontorZeitenContract as C
import de.chc.zeiten.FakeKontor
import de.chc.zeiten.KontorStatus
import de.chc.zeiten.MainActivity
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Look finding 12, „Zeit erfassen“ in the Zeiten app: no label or value of the time, name and rate fields is broken or cut, and
 * at normal text size the fields stand side by side. The same check for Kontor: `TimeEntryLabelsTest` in :app.
 * With LOOK_AUDIT=1 it also writes pictures to build/look/zeit_erfassen/. TEST data only.
 */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class TimeEntryLabelsTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private lateinit var kontor: FakeKontor

    @Before fun setUp() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext()) { method, _ ->
            when (method) {
                C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS -> C.bundle("[]")
                else -> null
            }
        }.install()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        de.chc.verbund.KontorConnection.retry() // the first read ran before the stand-in was there
        compose.waitForIdle()
    }
    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        if (::kontor.isInitialized) kontor.uninstall()
    }

    private val labels = listOf("Von", "Bis", "Pause Min.", "Stundensatz netto *", "MwSt.", "Name hinzufügen")
    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction())
    private fun box(label: String) = field(label).fetchSemanticsNode().let { it.positionInRoot to it.size }

    private fun picture(name: String) {
        if (looking) captureScreenRoboImage(File("build/look/zeit_erfassen/$name.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    private fun check(name: String, sideBySide: Boolean? = null) {
        val open = hasContentDescription("Zeit erfassen") and hasClickAction()
        compose.waitUntil(30_000) { compose.onAllNodes(open).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(open).performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Stundensatz netto *")).fetchSemanticsNodes().isNotEmpty() }

        fun bad(texts: List<String>) = compose.findings().filter { (it.kind == "BREAK" || it.kind == "CUT") && it.what in texts }.map { "${it.kind} ${it.what}: ${it.detail}" }
        picture("${name}_leer")
        val empty = bad(labels)
        val times = labels.take(3).map { box(it) }
        val person = box("Name hinzufügen")
        val add = hasText("Hinzufügen") and hasClickAction()
        val button = compose.onNode(add).fetchSemanticsNode().let { it.positionInRoot to it.size }

        val values = mapOf("Von" to "07:30", "Bis" to "16:00", "Pause Min." to "120", "Stundensatz netto *" to "145,00")
        values.forEach { (label, value) -> field(label).apply { performScrollTo(); performTextReplacement(value) } }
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
        field("Name hinzufügen").apply { performScrollTo(); performTextReplacement("TEST Carla") }
        compose.onNode(add).performScrollTo().assertIsEnabled().performClick()
        val chip = hasText("TEST Carla") and hasClickAction() and !hasSetTextAction()
        compose.waitUntil("„TEST Carla“ stands there as a person", 30_000) { compose.onAllNodes(chip).fetchSemanticsNodes().size == 1 }
    }

    @Config(fontScale = 1f) @Test fun phone100() = check("phone_100", sideBySide = true)
    @Config(fontScale = 1.5f) @Test fun phone150() = check("phone_150")
    @Config(fontScale = 2f) @Test fun phone200() = check("phone_200", sideBySide = false)
    @Config(qualifiers = TABLET, fontScale = 1f) @Test fun tablet100() = check("tablet_100", sideBySide = true)
    @Config(qualifiers = TABLET, fontScale = 1.5f) @Test fun tablet150() = check("tablet_150")
    @Config(qualifiers = TABLET, fontScale = 2f) @Test fun tablet200() = check("tablet_200")
}
