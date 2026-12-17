package de.chc.rechnung.guide

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.theme.DarkChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Build 742 (Claas 17.12.): Optionen → App → Darstellung „Immer dunkel“ switches the app at once. TEST data only. */
abstract class Guide742DarstellungBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun immerDunkel() {
        seedBase()
        startApp()
        if (phone) { waitFor(hasText("Mehr") and isSelectable()); tap(rail("Mehr")); tap(text("Optionen")) }
        else { waitFor(hasText("Optionen") and isSelectable()); tap(rail("Optionen")) }
        waitForText("Betrieb")
        tap(text("App"))
        scrollTo(text("Immer dunkel"))
        tap(text("Immer dunkel"))
        runBlocking {
            assertEquals(DarkChoice.DARK, app.settingsRepository.uiChoice(DarkChoice.KEY, DarkChoice.SYSTEM).first())
        }
        waitForText("Immer dunkel")
        shot(n("N742_04_darstellung_dunkel"), 4, text("Immer dunkel"))
        tap(text("Wie Android"))
        waitForText("Wie Android")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide742DarstellungTabletTest : Guide742DarstellungBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide742DarstellungPhoneTest : Guide742DarstellungBase() { override val phone = true }
