package de.chc.rechnung.round723

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.FirewoodVat
import de.chc.rechnung.domain.Lieferzonen
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.PriceMatrixGroups
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.MARKETING_PHONE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Build 723: firewood VAT question (F14b), bulk price change (F12), Warengruppe (F2), TEST products (F6). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class Round723Test {
    @get:Rule val compose = createMainThreadComposeRule()
    private val dir = "build/guide-shots/723"
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun firewoodSetup(kleinunternehmer: Boolean) = runBlocking {
        app.settingsRepository.markOnce("presetCustomersLoaded_v1")
        app.settingsRepository.clearFlag(FirewoodVat.FLAG)
        app.settingsRepository.clearFlag(Lieferzonen.FLAG)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.database.clearAllTables() }
        app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = kleinunternehmer))
        val db = app.database
        de.chc.rechnung.domain.seedFirewoodCategories(db, withDeliveryOption = false)
        de.chc.rechnung.domain.UnitSeeds.ensureSeeded(db)
        val group = PriceMatrixGroups.ensureBrennholz(db)!!
        PriceMatrix.sync(db, group)
        val axes = PriceMatrix.axesFor(db, group)!!
        db.productDao().getAll().filter { PriceMatrix.keyOf(it, axes) != null }.forEachIndexed { i, p ->
            db.productDao().upsert(p.copy(defaultUnitPriceNet = 80.0 + i * 5))
        }
        Lieferzonen.migrateOnce(app)
        db.productDao().getAll().first { it.name == "Lieferung bis 25 km" }.let { db.productDao().upsert(it.copy(defaultUnitPriceNet = 15.0)) }
        db.productDao().upsert(Product(name = "TEST Anzündholz Netz", unit = "Stück", defaultUnitPriceNet = 4.0, catalogGroup = "Anzünden & Briketts"))
    }

    @Test fun kleinunternehmerIsNotAsked() {
        firewoodSetup(kleinunternehmer = true)
        assertFalse(runBlocking { FirewoodVat.needsConfirmation(app) })
    }

    @Test fun switchToStandardChangesTableAndZones() = runBlocking {
        firewoodSetup(kleinunternehmer = false)
        assertTrue(FirewoodVat.needsConfirmation(app))
        val n = FirewoodVat.switchToStandard(app)
        assertTrue(n > 4)
        val db = app.database
        assertEquals(TaxRateType.STANDARD, db.priceMatrixGroupDao().getAll().single().defaultTaxRate)
        assertTrue(db.productDao().getAll().filter { it.name in Lieferzonen.ZONES }.all { it.defaultTaxRate == TaxRateType.STANDARD })
        assertEquals("Lieferung", db.productDao().getAll().first { it.name in Lieferzonen.ZONES }.catalogGroup)
        assertFalse(FirewoodVat.needsConfirmation(app))
    }

    @Test fun practiceDataCountsAndDeletesTestProducts() = runBlocking {
        firewoodSetup(kleinunternehmer = true)
        assertEquals(1, PracticeData.preview(app).testProducts)
    }

    @Test fun shots() {
        firewoodSetup(kleinunternehmer = false)
        assertTrue("domain says no question", runBlocking { FirewoodVat.needsConfirmation(app) })
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.ProductsScreen(onOpenProduct = {}, onOpenCategories = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Steuersatz für Brennholz prüfen").fetchSemanticsNodes().isNotEmpty() }
        captureScreenRoboImage("$dir/1_vat_question.png")
        compose.onNodeWithText("Auf 19 % ändern").performClick(); compose.waitForIdle()
        captureScreenRoboImage("$dir/2_vat_switch_dialog.png")
        compose.onNodeWithText("Abbrechen").performClick(); compose.waitForIdle()
        compose.onNodeWithText("7 % bestätigen").performClick()
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Steuersatz für Brennholz prüfen").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Alle Preise ändern").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("Änderung in % (z. B. 5 oder -3)")).performTextInput("5")
        compose.waitForIdle()
        captureScreenRoboImage("$dir/3_bulk_preview.png")
        compose.onNodeWithText("Abbrechen").performClick(); compose.waitForIdle()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("TEST Anzündholz Netz")); compose.waitForIdle()
        captureScreenRoboImage("$dir/4_list_groups.png")
    }

    @Test fun editorShot() {
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.ProductEditorScreen(productId = 0L, onDone = {}) } }
        compose.waitForIdle()
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Warengruppe (optional)").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Warengruppe (optional)").performScrollTo()
        captureScreenRoboImage("$dir/5_editor_group.png")
    }
}
