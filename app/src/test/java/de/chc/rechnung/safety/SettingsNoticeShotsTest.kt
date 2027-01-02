package de.chc.rechnung.safety

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.MainActivity
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.guide.MARKETING_PHONE
import de.chc.rechnung.ui.components.DamagedFiles
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 773: Kontor starts with a garbage settings file and no copy, says so once, and also shows the sentence for a restored
 * copy. Pictures for phone and tablet go to build/shots/773. TEST data only.
 */
private fun startDamaged(compose: androidx.compose.ui.test.junit4.ComposeTestRule, size: String) {
    val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    app.preferencesDataStoreFile("business_settings").apply { parentFile!!.mkdirs() }.writeBytes(ByteArray(300) { (it * 37 + 11).toByte() })
    ActivityScenario.launch(MainActivity::class.java).use {
        for ((what, shot) in listOf(DamagedFiles.SETTINGS_LOST to "ohne-Kopie", DamagedFiles.SETTINGS_RESTORED to "aus-Kopie")) {
            if (what == DamagedFiles.SETTINGS_RESTORED) DamagedFiles.tell(app, what)
            val sentence = DamagedFiles.message(listOf(what))
            compose.waitUntil(90_000) { compose.onAllNodesWithText(sentence).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            captureScreenRoboImage("build/shots/773/$size-$shot.png")
            compose.onNodeWithText("OK").performClick()
            compose.waitForIdle()
            assertTrue(DamagedFiles.pending(app).isEmpty())
        }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class SettingsNoticeShotsTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun phone() = startDamaged(compose, "Handy")
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class SettingsNoticeTabletShotsTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun tablet() = startDamaged(compose, "Tablet")
}
