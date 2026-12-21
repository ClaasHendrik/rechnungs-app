package de.chc.rechnung.guide

import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Qualifier of the friend's tablet (PEAQ PET 11080, 2000 × 1200 px, landscape). */
const val TABLET = "w1333dp-h800dp-land-hdpi"
/** 768: phone size used for the phone twins (same as the newer phone walks). */
const val PHONE_GUIDE = "w360dp-h740dp-xhdpi"

/** T01 „Die App kennenlernen“. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT01Test : GuideHarness() {

    @Test
    fun t01() {
        seedBase()
        startApp()

        // 1: the app is open (start page = invoices).
        waitFor(androidx.compose.ui.test.hasContentDescription("Neue Rechnung"))
        shot("T01_01_app_offen")

        // 2: the rail on the left with five entries.
        shot("T01_02_leiste", 2, rail("Start"), rail("Rechnungen"), rail("Kunden"), rail("Geld"), rail("Mehr"))

        // 3: Kunden.
        tap(rail("Kunden"))
        waitForText("Kundendatenbank")
        shot("T01_03_kunden", 3, rail("Kunden"))

        // 4: plus button.
        shot("T01_04_plus", 4, desc("Neuer Kunde"))
        tap(desc("Neuer Kunde"))

        // 5: type "Übung" into Name.
        waitFor(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.hasText("Name"))
        type(field("Name"), "Übung")
        shot("T01_05_name", 5, field("Name"))

        // 6: rotating is done on the device (no picture).
        // 7: the arrow at the top left of the form.
        shot("T01_07_zurueck", 7, desc("Zurück"))
        tap(desc("Zurück"))
        shot("T01_07b_zurueck_ergebnis")
    }
}

/** First start: the three confirmations (done together on Saturday). Kept separate from T01. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
class GuideErststartTest : GuideHarness() {
    @Test
    fun erststart() {
        seedBase(consent = false)
        startApp()
        waitForText("Weiter")
        shot("Erststart_01_Bestaetigungen")
        val boxes = compose.onAllNodes(isToggleable())
        for (i in 0 until boxes.fetchSemanticsNodes().size) boxes[i].performScrollTo().performClick()
        compose.waitForIdle()
        scrollTo(text("Weiter"))
        shot("Erststart_02_Weiter", null, text("Weiter"))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT01TestPhone : GuideT01Test() { override val phonePrefix = true }
