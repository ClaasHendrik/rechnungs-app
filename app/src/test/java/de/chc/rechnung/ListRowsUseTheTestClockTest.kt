package de.chc.rechnung

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A list prepares its next rows in advance and looks at the clock to see whether there is time left. On a phone that is
 * the same clock the frames use. In a test the frames start near 0, while `System.nanoTime` is the time since the
 * computer was switched on, so the list waited, frame by frame, until the test had caught up with the computer.
 *
 * Looks at the test's clock only, so the result does not depend on how fast or how long the computer runs: without
 * `instrumentedPackages` in test-shared/resources/de/chc/robolectric.properties it moves on by the computer's whole
 * running time. Rows that hold a list of their own, and real drawing, are needed to see it in full.
 */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ListRowsUseTheTestClockTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aListIsReadyAfterAFewFrames() {
        rule.setContent {
            LazyColumn(Modifier.fillMaxSize().testTag("list")) {
                items(200) { row -> LazyRow { items(50) { Text("TEST $row $it", Modifier.size(90.dp, 60.dp)) } } }
            }
        }
        rule.waitForIdle()
        val before = SystemClock.uptimeMillis()
        rule.onNodeWithTag("list").performTouchInput { down(center); moveBy(Offset(0f, -200f)); up() }
        rule.waitForIdle()
        val moved = SystemClock.uptimeMillis() - before
        assertTrue("the test's clock moved on by $moved ms for one short scroll", moved < 10_000)
    }
}
