package de.chc.rechnung

import android.os.Looper
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/** [createMainThreadComposeRule]: an effect that waited for another thread goes on, and draws, on the main thread. */
@RunWith(AndroidJUnit4::class)
class MainThreadComposeRuleTest {
    @get:Rule val compose = createMainThreadComposeRule()

    private val offMain: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private fun check(where: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) offMain += "$where on ${Thread.currentThread().name}"
    }

    @Test fun effectsAndRecompositionStayOnTheMainThread() {
        val rounds = 20
        compose.setContent {
            var n by remember { mutableIntStateOf(0) }
            check("composition")
            LaunchedEffect(Unit) {
                repeat(rounds) {
                    withContext(Dispatchers.IO) { Thread.sleep(5) } // like a database query
                    check("effect")
                    n++
                }
            }
            Text("TEST $n")
        }
        compose.waitUntil(UI_WAIT_MS) { runCatching { compose.onNodeWithText("TEST $rounds").assertExists() }.isSuccess }
        assertEquals(emptyList<String>(), offMain.distinct())
    }

    /** waitUntil with a condition that never looks at the screen must still let effects go on (see waitDb in ScreenWalk). */
    @Test fun effectsGoOnWhileATestOnlyWaitsForData() {
        var done = false
        compose.setContent {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Thread.sleep(50) }; done = true }
        }
        compose.waitUntil(UI_WAIT_MS) { done }
    }

    /** The test clock still skips waiting times: an hour in an effect takes no real hour. */
    @Test fun delaysStillUseTheTestClock() {
        var done = false
        compose.setContent {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Thread.sleep(5) }; delay(3_600_000); done = true }
        }
        val before = compose.mainClock.currentTime
        compose.waitUntil(UI_WAIT_MS) { compose.mainClock.advanceTimeBy(600_000); done }
        assertTrue(compose.mainClock.currentTime - before >= 3_600_000)
    }
}

/** The same for [createMainThreadAndroidComposeRule], the rule of tests that start an activity. */
@RunWith(AndroidJUnit4::class)
class MainThreadAndroidComposeRuleTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun effectsStayOnTheMainThread() {
        val offMain: MutableList<String> = Collections.synchronizedList(mutableListOf())
        var rounds = 0
        compose.setContent {
            LaunchedEffect(Unit) {
                repeat(20) {
                    withContext(Dispatchers.IO) { Thread.sleep(5) }
                    if (Looper.myLooper() != Looper.getMainLooper()) offMain += Thread.currentThread().name
                    rounds++
                }
            }
        }
        compose.waitUntil(UI_WAIT_MS) { rounds == 20 }
        assertEquals(emptyList<String>(), offMain.distinct())
    }
}
