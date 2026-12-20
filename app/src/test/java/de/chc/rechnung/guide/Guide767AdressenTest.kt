package de.chc.rechnung.guide

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.screens.AddressDraft
import de.chc.rechnung.ui.screens.AddressesState
import de.chc.rechnung.ui.screens.CustomerAddressesStore
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 767 (Claas 20.12.2026): TF 170 – further addresses in the customer editor and on the customer page. TEST data only. */
abstract class Guide767AdressenBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun adressen() {
        seedBase()
        runBlocking {
            val c = app.database.customerDao().getAll().first { it.name == "Gasthof Zur Linde GmbH" }
            CustomerAddressesStore.save(app.database, c.copy(iban = "DE89370400440532013000"), AddressesState(listOf(
                AddressDraft(label = "Lager Nord", street = "Feldweg", houseNumber = "4", postalCode = "29998", city = "Beispielstadt"),
                AddressDraft(label = "Festwiese", street = "Am Anger", houseNumber = "1", postalCode = "29999", city = "Musterdorf"))))
        }
        startApp()
        goTo("Kunden")
        waitForText("Gasthof Zur Linde GmbH", substring = true)
        tap(text("Gasthof Zur Linde GmbH", substring = true))
        waitForText("Kunde bearbeiten")
        scrollTo(text("IBAN (freiwillig)"))
        shot(n("N767_01_kunde_iban_adressen"), 1, text("IBAN (freiwillig)"))
        scrollTo(text("Weitere Adresse (z. B. Lieferadresse)"))
        shot(n("N767_02_kunde_weitere_adressen"), 1, desc("Lager Nord: Rechnungsadresse"))
        scrollTo(text("Rechnungshistorie anzeigen"))
        tap(text("Rechnungshistorie anzeigen"))
        waitFor(hasText("Lager Nord · Lieferadresse"))
        shot(n("N767_03_kundenhistorie_adressen"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide767AdressenTabletTest : Guide767AdressenBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide767AdressenPhoneTest : Guide767AdressenBase() { override val phone = true }
