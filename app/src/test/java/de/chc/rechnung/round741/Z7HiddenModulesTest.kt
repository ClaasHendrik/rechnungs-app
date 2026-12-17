/* 741 (Z7): with the Zeiten module switched off, the main app shows no way into it. TEST data only. */
package de.chc.rechnung.round741

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.BuildConfig
import de.chc.rechnung.Modules
import de.chc.rechnung.guide.GuideHarness
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Z7HiddenModulesTest : GuideHarness() {
    /** Builds for testers ship with the module off. */
    @Test fun buildDefaultIsOff() {
        assertFalse(BuildConfig.MODULE_ZEITEN)
        assertFalse(Modules.zeiten)
    }

    @Test fun noEntryPoints() {
        seedBase()
        startApp()
        tap(rail("Home")); waitForText("Belege & Ausgaben ansehen")
        compose.onAllNodes(hasText("Zeit erfassen")).assertCountEquals(0)
        compose.onAllNodes(hasText("Zeiten & Projekte", substring = true)).assertCountEquals(0)
        tap(rail("Optionen")); waitForText("Betrieb")
        compose.onAllNodes(hasText("Zeiten & Projekte", substring = true)).assertCountEquals(0)
    }
}
