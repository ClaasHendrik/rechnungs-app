package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.Abo
import de.chc.rechnung.domain.DebugEntitlement
import de.chc.rechnung.domain.Entitlement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 747 (module session, block 2): subscription switch without billing. „Beendet“ in the Testbereich makes the app
 * read-only: a new invoice shows „Nur noch Lesen“, the backup page still opens; „Aktiv“ unlocks again. TEST data only.
 */
abstract class Guide747AboBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @After fun aboBack() { Abo.setDebug(app, Entitlement.Stand.AKTIV) }

    @Test fun beendetHeisstNurLesen() {
        seedBase()
        startApp()
        assertEquals("default without billing", Entitlement.Stand.AKTIV, Abo.stand)
        goTo("Testbereich")
        waitForText("Abo (zum Testen)")
        tap(text("Beendet"))
        assertTrue(Abo.readOnly)
        assertEquals(Entitlement.Stand.BEENDET, DebugEntitlement.stand(app))
        shot(n("N747_06_abo_testbereich"), 1, text("Beendet"))

        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Nur noch Lesen")
        waitForText("Ihr Kontor-Abo ist beendet.")
        shot(n("N747_07_nur_lesen"))
        tap(text("Zurück"))

        goTo("Datensicherung")
        waitForText("Datensicherung", substring = true)

        goTo("Testbereich")
        waitForText("Abo (zum Testen)")
        tap(text("Aktiv"))
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Kunde", substring = true)
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasText("Nur noch Lesen")).fetchSemanticsNodes().size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide747AboTabletTest : Guide747AboBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide747AboPhoneTest : Guide747AboBase() { override val phone = true }
