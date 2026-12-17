package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.Abo
import de.chc.rechnung.domain.DebugEntitlement
import de.chc.rechnung.domain.Entitlement
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 747 (Claas 17.12.2026): free version – „Kostenlos“ in the Testbereich; the Start page says how many customers are
 * free; a 4th customer shows the calm „Kostenloses Kontor“ page; „Abo“ lifts it. Fictional „Testkunde“ names (counted;
 * „TEST…“ is practice data and never counted).
 */
abstract class Guide747AboBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @After fun aboBack() { Abo.setDebug(app, Entitlement.Stand.AKTIV) }

    @Test fun kostenlosDreiKunden() {
        seedBase()
        runBlocking { listOf("Testkunde A", "Testkunde B", "Testkunde C").forEach { app.database.customerDao().upsert(Customer(name = it, street = "Weg", houseNumber = "1", postalCode = "11111", city = "Testort")) } }
        startApp()
        assertEquals("default without billing", Entitlement.Stand.AKTIV, Abo.stand)
        goTo("Testbereich")
        waitForText("Abo (zum Testen)")
        tap(text("Kostenlos"))
        assertEquals(Entitlement.Stand.KOSTENLOS, DebugEntitlement.stand(app))
        shot(n("N747_06_abo_testbereich"), 1, text("Kostenlos"))

        goTo("Start")
        waitForText("Kostenloses Kontor: 3 von 3 Kunden angelegt", substring = true)
        shot(n("N747_07_start_kostenlos"), 1, text("Kostenloses Kontor", substring = true))

        goTo("Kunden")
        waitFor(hasContentDescription("Neuer Kunde")); tap(desc("Neuer Kunde"))
        waitForText("Mit dem kostenlosen Kontor können Sie 3 Kunden anlegen", substring = true)
        shot(n("N747_08_kostenlos_kunden"))
        tap(text("Zurück"))

        goTo("Testbereich")
        waitForText("Abo (zum Testen)")
        tap(text("Abo"))
        goTo("Kunden")
        waitFor(hasContentDescription("Neuer Kunde")); tap(desc("Neuer Kunde"))
        waitForText("Name", substring = true)
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasText("Kostenloses Kontor")).fetchSemanticsNodes().size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide747AboTabletTest : Guide747AboBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide747AboPhoneTest : Guide747AboBase() { override val phone = true }
