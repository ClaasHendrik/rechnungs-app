package de.chc.rechnung.guide

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.concurrent.thread

/** The harness finds what appears a moment after it started to look, and says what was there when something never comes. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideHarnessWaitTest : GuideHarness() {
    private val loaded = mutableStateOf(false)

    private fun page() = compose.setContent {
        Column {
            Text("TEST Kopf")
            if (loaded.value) {
                OutlinedTextField("", {}, label = { Text("TEST Feld") })
                Text("TEST Text")
                Text("x", Modifier.semantics { contentDescription = "TEST Knopf" })
            }
        }
    }

    /** The first look is done long before the page has loaded, as with a slow database. */
    private fun later(find: () -> Unit) {
        page(); compose.waitForIdle()
        val loading = thread { Thread.sleep(1_000); loaded.value = true }
        find()
        loading.join()
    }

    @Test fun fieldThatComesLater() = later { field("TEST Feld").assertIsDisplayed() }
    @Test fun textThatComesLater() = later { text("TEST Text").assertIsDisplayed() }
    @Test fun descriptionThatComesLater() = later { desc("TEST Knopf").assertIsDisplayed() }

    @Test fun aWaitThatRunsOutSaysWhatWasThere() {
        page()
        val e = assertThrows(AssertionError::class.java) { waitFor(hasText("TEST fehlt"), timeoutMs = 500) }
        assertTrue(e.message, "TEST fehlt" in e.message!! && "window 1 shows: TEST Kopf\n" in e.message!!)
        assertTrue(e.message, Regex("picture: (.*)").find(e.message!!)!!.groupValues[1].let { java.io.File(it) }.let { it.length() > 0 && it.delete() })
    }
}
