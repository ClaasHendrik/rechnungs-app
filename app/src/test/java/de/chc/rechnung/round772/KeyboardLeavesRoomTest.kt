/* One test per class: the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.round772

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.keyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The owner, TF 146: with the keyboard open „Speichern“ could not be reached. Here in all of Kontor, in the customer form: the
 * field stays in sight, the form scrolls to its button above the keyboard, and Kontor's own bar leaves no second gap.
 * With LOOK_AUDIT=1 it also writes pictures to build/look/keyboard/.
 */
abstract class KeyboardLeavesRoom(private val name: String, private val keyboardDp: Int) : GuideHarness() {
    @Suppress("UNCHECKED_CAST") private fun keyboard(dp: Int) = (compose as AndroidComposeTestRule<*, ComponentActivity>).keyboard(dp, barDp = BAR)
    private fun navEnds(): Dp = compose.onNode(hasText("Kunden") and isSelectable()).getUnclippedBoundsInRoot().bottom
    private fun shoot(step: String) {
        if (System.getenv("LOOK_AUDIT") == "1") captureScreenRoboImage(File("build/look/keyboard/${name}_$step.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    protected fun check(bottomBar: Boolean) {
        seedBase(); startApp(); goTo("Kunden"); waitFor(hasContentDescription("Neuer Kunde")); desc("Neuer Kunde").performClick()
        keyboard(0)
        val field = hasText("Notizen") and hasSetTextAction()
        waitFor(field)
        val end = compose.onRoot().getUnclippedBoundsInRoot().bottom
        val edge = end - keyboardDp.dp
        val gap = end - navEnds()
        compose.onNode(field).performScrollTo().performClick()
        keyboard(keyboardDp); shoot("typing")
        val typed = compose.onNode(field).getUnclippedBoundsInRoot()
        val save = compose.onNode(hasText("Unvollständig speichern")).performScrollTo().getUnclippedBoundsInRoot(); shoot("end")
        println("KEYBOARD $name: from $edge; field ${typed.top} to ${typed.bottom}; save ${save.top} to ${save.bottom}; bar ends ${navEnds()}, closed $gap above the end")
        assertTrue("the field being typed in is covered: ${typed.top} to ${typed.bottom}, keyboard from $edge", typed.top < edge && typed.bottom <= edge)
        assertTrue("the button is covered: ${save.bottom}, keyboard from $edge", save.bottom <= edge)
        if (bottomBar) {
            assertTrue("Kontor's bar stands on the keyboard without Android's bar between: ${edge - navEnds()}, closed $gap", edge - navEnds() <= gap - BAR.dp + 1.dp && navEnds() <= edge)
        }
        keyboard(0)
        assertEquals("closed: everything as before", gap.value, (end - navEnds()).value, 0.6f)
    }

    private companion object { const val BAR = 24 }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class KeyboardLeavesRoomPhoneTest : KeyboardLeavesRoom("phone_100", 300) { @Test fun reachesTheEnd() = check(bottomBar = true) }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class KeyboardLeavesRoomLargeTextTest : KeyboardLeavesRoom("phone_200", 300) { override val fontScaleOverride = 2f; @Test fun reachesTheEnd() = check(bottomBar = true) }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class KeyboardLeavesRoomTabletTest : KeyboardLeavesRoom("tablet_100", 380) { @Test fun reachesTheEnd() = check(bottomBar = false) }
