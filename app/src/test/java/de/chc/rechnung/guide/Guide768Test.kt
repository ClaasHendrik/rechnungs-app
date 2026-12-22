package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 768 (Claas's test feedback 21.12.2026): company data with required stars; „Abschließen“ greyed while something is missing. */
abstract class Guide768Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun firmendaten() {
        seedBase()
        startApp()
        goTo("Einstellungen")
        waitForText("Bitte füllen Sie alle mit * markierten Felder aus.")
        scrollTo(text("Bitte füllen Sie alle mit * markierten Felder aus."))
        shot(n("N768_01_firmendaten"), 1, text("Bitte füllen Sie alle mit * markierten Felder aus."))
    }

    @Test fun abschliessenGrau() {
        seedBase()
        runBlocking {
            val s = app.settingsRepository.settingsFlow.first()
            app.settingsRepository.save(s.copy(taxNumber = "", vatId = ""))
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            GuideSeed.draft(app, c, qty = 2.0)
        }
        startApp()
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        Thread.sleep(300); compose.waitForIdle()
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])
        waitForText("Zum Abschließen fehlt noch", substring = true)
        scrollTo(text("Zum Abschließen fehlt noch", substring = true))
        shot(n("N768_02_abschliessen_grau"), 1, text("Rechnung abschließen (Nummer vergeben)"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET)
class Guide768TabletTest : Guide768Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class Guide768PhoneTest : Guide768Base() { override val phone = true }
