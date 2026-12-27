package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.ui.components.Unfinished
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Two orders are left unsaved, one of them still in 771: after the update and a restart each one has its own input. TEST data only. */
abstract class TwoOrdersUnsaved(private val name: String) : GuideHarness() {
    private fun open(customer: String) {
        goTo("Aufträge"); waitForText(customer, substring = true); tap(text(customer, substring = true))
        compose.waitUntil(UI_TIMEOUT_MS) { listOf("Weiter bearbeiten", "Notizen").any { compose.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() } }
    }

    @Test fun eachOrderHasItsOwn() {
        seedBase()
        runBlocking {
            for ((id, who) in listOf(902L to "TEST Familie Slot", 903L to "TEST Familie Zwei")) {
                app.database.customerDao().upsert(Customer(id = id, name = who, customerNumber = "K-$id"))
                app.database.orderDao().upsert(Order(id = id, customerId = id, orderDate = LocalDate.of(2026, 12, 20)))
            }
        }
        // As 771 left it, written by its code for order 902.
        Unfinished.clearAll(app)
        File(app.filesDir, "unfinished/order.bin").writeBytes(javaClass.getResourceAsStream("/unfinished771/order-902.bin")!!.readBytes())
        startApp()
        open("TEST Familie Zwei"); scrollTo(field("Notizen")); type(field("Notizen"), "TEST Notiz zwei")
        compose.waitUntil(UI_TIMEOUT_MS) { Unfinished.list(app, "order", 903).isNotEmpty() }
        restartApp()
        open("TEST Familie Slot"); shot(name, 1, text("Weiter bearbeiten")); tap(text("Weiter bearbeiten")); waitForText("TEST Notiz aus 771")
        goTo("Kunden"); restartApp()
        open("TEST Familie Zwei"); tap(text("Weiter bearbeiten")); waitForText("TEST Notiz zwei")
        assertEquals(1, Unfinished.list(app, "order", 902).size)
    }

    /** The page with more than one kept input of the same form; also a picture. */
    @Test fun moreThanOne() {
        seedBase(); Unfinished.clearAll(app)
        for (i in 1L..3L) File(app.filesDir, "unfinished/invoice.0.$i.refused").writeBytes(javaClass.getResourceAsStream("/unfinished771/invoice-new.bin")!!.readBytes())
        startApp(); goTo("Rechnungen"); waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Weitere nicht gespeicherte Eingaben: 2")
        scrollTo(text("Die nächste ansehen")); shot(name + "_mehrere", 1, text("Die nächste ansehen"))
        tap(text("Weiter bearbeiten")); waitForText("TEST Rechnung aus 771")
        assertEquals(3, Unfinished.list(app, "invoice").size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class TwoOrdersUnsavedTabletTest : TwoOrdersUnsaved("U772_auftrag")
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class TwoOrdersUnsavedPhoneTest : TwoOrdersUnsaved("phone__U772_auftrag")
