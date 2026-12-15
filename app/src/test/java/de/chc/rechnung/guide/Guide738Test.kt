package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Build 738, module "Zeiten & Projekte": project from an order (button on the order, the order's hours in less weight
 * on the project with the warning about its own draft invoice) and orders without a project in the overview.
 * Tablet and phone. TEST data only.
 */
abstract class Guide738Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun seed() = runBlocking {
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10738", name = "TEST Familie Kern", street = "Hauptstraße", houseNumber = "9", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10738" }.id
        val montage = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        fun order(street: String, hours: Double, confirm: Boolean) = runBlocking {
            val id = app.orderRepository.save(
                Order(customerId = customerId, orderDate = LocalDate.now().minusDays(2), deliveryAddressEnabled = true,
                    deliveryStreet = street, deliveryHouseNumber = "2", deliveryPostalCode = "67471", deliveryCity = "Elmstein"),
                listOf(
                    OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = hours, unit = "Stunde", unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = montage.id),
                    OrderLineItem(orderId = 0, position = 1, description = "TEST Kaminofen", quantity = 1.0, unit = "Stück", unitPriceNet = 1800.0, taxRateType = TaxRateType.STANDARD),
                )
            )
            if (confirm) app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        }
        order("Am Hang", 6.0, confirm = true)
        order("Talweg", 3.0, confirm = false)
    }

    @Test fun auftrag() {
        seedBase(); seed()
        startApp()
        if (phone) waitFor(hasText("Aufträge") and isSelectable()) else waitFor(hasText("Aufträge") and isSelectable())
        tap(rail("Aufträge"))
        waitForText("TEST Familie Kern", substring = true)
        tap(compose.onAllNodes(hasText("TEST Familie Kern", substring = true) and hasClickAction())[0])
        waitForText("Zeiten erfassen – Projekt anlegen")
        compose.onAllNodes(hasText("Zeiten erfassen – Projekt anlegen") and hasClickAction())[0].performScrollTo()
        compose.waitForIdle()
        shot(n("N738_01_auftrag"), 1, text("Zeiten erfassen – Projekt anlegen"))
        compose.onAllNodes(hasText("Zeiten erfassen – Projekt anlegen") and hasClickAction())[0].performClick()
        compose.waitForIdle()
        waitForText("beauftragt, nicht erfasst", substring = true)
        shot(n("N738_02_projekt"), 2, text("beauftragt, nicht erfasst", substring = true))
        if (phone) { tap(rail("Mehr")); tap(text("Optionen")) } else tap(rail("Optionen"))
        waitForText("Betrieb")
        tap(text("App"))
        scrollTo(text("Zeiten & Projekte"))
        tap(text("Zeiten & Projekte"))
        waitForText("Aufträge ohne Projekt")
        scrollTo(text("Aufträge ohne Projekt"))
        shot(n("N738_03_uebersicht"), 3, text("Aufträge ohne Projekt"))
        tap(compose.onAllNodes(hasText("Projekt anlegen") and hasClickAction())[0])
        waitForText("Achtung: Der Auftrag hat schon einen Rechnungsentwurf", substring = true)
        scrollTo(text("Achtung: Der Auftrag hat schon einen Rechnungsentwurf", substring = true))
        shot(n("N738_04_warnung"), 4, text("Achtung: Der Auftrag hat schon einen Rechnungsentwurf", substring = true))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide738TabletTest : Guide738Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide738PhoneTest : Guide738Base() { override val phone = true }
