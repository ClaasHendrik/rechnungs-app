package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Drives the Aufträge screens through the real app shell: the order list, the Tourenliste dialog
 * (selection and driving order) and the "Lieferschein" section of the order editor. Printing and
 * sharing are not triggered (no PrintManager under Robolectric). One test per class (shared DB
 * singleton, see OrderRepositoryTest). Screenshots land in build/guide-shots.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
class OrdersUiSmokeTest : GuideHarness() {

    @Test
    fun tourDialogAndLieferscheinSection() {
        seedBase()
        runBlocking {
            val db = app.database
            val product = db.productDao().observeAll().first().first { it.name.startsWith("Buche, ofenfertig") && it.name.endsWith("Abholung") }
            val customers = db.customerDao().observeAll().first().sortedBy { it.customerNumber }
            for ((i, customer) in customers.take(3).withIndex()) {
                val id = app.orderRepository.save(
                    Order(customerId = customer.id, orderDate = LocalDate.of(2026, 11, 2 + i), notes = if (i == 0) "Hund im Hof, bitte hupen" else ""),
                    listOf(OrderLineItem(
                        orderId = 0, position = 0, description = product.name, quantity = 2.0 + i, unit = product.unit,
                        unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate,
                        attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id
                    ))
                )
                // The third order stays "Offen": it must not show up in the tour picker.
                if (i < 2) app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
            }
        }
        val names = runBlocking { app.database.customerDao().observeAll().first().sortedBy { it.customerNumber }.map { it.name } }

        startApp()
        tap(rail("Aufträge"))
        waitForText(names[0])
        shot("orders_01_liste")

        // Tourenliste: only the two confirmed orders are offered, oldest first.
        tap(desc("Tourenliste"))
        waitForText("Die Reihenfolge ist die Fahrtreihenfolge", substring = true)
        shot("orders_02_tour_dialog")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText(names[0])).fetchSemanticsNodes().isNotEmpty())
        assertEquals("two arrow pairs for the two offered orders", 2, compose.onAllNodesWithContentDescription("Nach oben").fetchSemanticsNodes().size)

        // Move the second stop up; the dialog stays open and still offers both.
        compose.onAllNodes(hasContentDescription("Nach oben"))[1].performClick()
        compose.waitForIdle()
        shot("orders_03_tour_dialog_umsortiert")
        tap(text("Abbrechen"))

        // Order editor: the Lieferschein section with both documents.
        tap(text(names[0]))
        waitForText("Lieferschein für den Kunden")
        shot("orders_05_editor_gesperrt_oben")
        scrollTo(text("Fahrerliste (intern)"))
        shot("orders_04_editor_lieferschein")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Fahrerliste (intern)")).fetchSemanticsNodes().isNotEmpty())

        // A confirmed order is final: shown read-only (no form fields, no Speichern), but delivery stages and
        // documents stay available; the Liefer-Nr. is visible in the list and in the editor.
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Speichern")).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Bestell-Nr. des Kunden (optional)")).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Schließen")).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Liefer-Nr. L-", substring = true)).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("L-", substring = true)).fetchSemanticsNodes().size >= 3)

        // An order that is still open stays fully editable, including the customer's own order number.
        tap(text(names[2]))
        waitForText("Bestell-Nr. des Kunden (optional)")
        type(field("Bestell-Nr. des Kunden (optional)"), "B-4711")
        shot("orders_06_editor_offen")
        scrollTo(text("Positionen"))
        shot("orders_07_editor_offen_positionen")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Speichern")).fetchSemanticsNodes().isNotEmpty())
    }
}
