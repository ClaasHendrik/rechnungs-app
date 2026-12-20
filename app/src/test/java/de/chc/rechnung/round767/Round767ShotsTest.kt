package de.chc.rechnung.round767

import de.chc.rechnung.data.CustomerAddress
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.round764.installExtraApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Test-protocol screenshots for TF 168 (Kontor side: „Termine“ on Home, „Termin planen“ on the customer page) and
 * TF 170 (further addresses in the customer editor), phone and tablet. Output: build/guide-shots/K767_*.png. TEST data only.
 */
abstract class Round767Shots(private val device: String) : GuideHarness() {
    @Test fun shots() {
        seedBase()
        runBlocking {
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(iban = "DE89370400440532013000"))
            app.database.customerAddressDao().upsertAddress(CustomerAddress(customerId = c, label = "TEST Lager Nord",
                street = "TEST Lagerweg", houseNumber = "4", postalCode = "67471", city = "Elmstein", isDelivery = true))
        }
        installExtraApps("de.chc.termine")
        startApp()
        waitForText("Termine")
        Thread.sleep(300); compose.waitForIdle()
        shot("K767_${device}_01_start_termine", 1, text("Termine"))
        goTo("Kunden"); waitForText("TEST Maria Beispiel")
        tap(text("TEST Maria Beispiel")); waitForText("Rechnungshistorie anzeigen")
        scrollTo(text("Weitere Adresse (z. B. Lieferadresse)"))
        shot("K767_${device}_02_adressen", 2, text("TEST Lager Nord"))
        scrollTo(text("Rechnungshistorie anzeigen")); tap(text("Rechnungshistorie anzeigen"))
        waitForText("Termin planen (in Termine)")
        shot("K767_${device}_03_termin_planen", 3, text("Termin planen (in Termine)"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Round767ShotsPhoneTest : Round767Shots("phone")

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Round767ShotsTabletTest : Round767Shots("tablet")
