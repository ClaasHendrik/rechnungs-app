package de.chc.rechnung.round769

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.ProductEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** C-7 finding 1: „Artikel löschen“ asks first. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769ProductDeleteTest : GuideHarness() {

    @Test
    fun deleteAsksFirst() {
        seedBase()
        val id = runBlocking {
            app.database.productDao().upsert(Product(name = "TEST Buche", unit = "SRM", defaultUnitPriceNet = 110.0, defaultTaxRate = TaxRateType.REDUCED))
        }
        var done = false
        compose.setContent { RechnungTheme { ProductEditorScreen(id) { done = true } } }
        fun product() = runBlocking { app.database.productDao().getById(id) }
        val button = hasText("Artikel löschen") and hasClickAction()

        waitFor(button)
        compose.onAllNodes(button)[0].performScrollTo()
        tap(compose.onAllNodes(button)[0])
        waitForText("Artikel löschen?")
        shot("C7_01_artikel_loeschen")
        tap(text("Abbrechen"))
        assertNotNull(product())
        assertEquals(false, done)

        tap(compose.onAllNodes(button)[0])
        waitForText("Artikel löschen?")
        // The dialog's red button is the last node with this text.
        tap(compose.onAllNodes(button).let { it[it.fetchSemanticsNodes().size - 1] })
        compose.waitUntil(UI_TIMEOUT_MS) { done }
        assertNull(product())
    }
}
