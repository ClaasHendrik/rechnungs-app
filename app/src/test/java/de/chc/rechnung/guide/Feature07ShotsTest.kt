package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the 0.7 Produkt-/Preiserfassung features (F1-F5) for the
 * feature-overview document and tester handout. Not test cases in their own
 * right (see the existing T-series for those) - just visual material.
 */

/** Products screen: the generalized, keyboard-navigable Brennholz price matrix. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class Feature07PriceMatrixShotTest : GuideHarness() {
    @Test
    fun priceMatrix() {
        seedBase()
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Artikel & Leistungen")
        waitForText("Preistabellen")
        shot("F07_01_preismatrix")
    }
}

/** Product editor: the chip-row unit picker (type, then unit of that type). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class Feature07UnitPickerShotTest : GuideHarness() {
    @Test
    fun unitPicker() {
        seedBase()
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Artikel & Leistungen")
        waitForText("Preistabellen")
        tap(desc("Neuen Artikel anlegen"))
        waitForText("Einheit")
        type(field("Bezeichnung"), "Anfahrt")
        shot("F07_02_einheit_chips")
    }
}

/** A free invoice line saved into the catalog, without touching the invoice. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class Feature07SaveLineAsProductShotTest : GuideHarness() {
    @Test
    fun saveLineAsProduct() {
        seedBase()
        val draftId = runBlocking {
            val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val templateId = app.database.invoiceTemplateDao().getDefault()!!.id
            app.invoiceRepository.saveDraft(
                Invoice(customerId = customerId, templateId = templateId),
                listOf(
                    InvoiceLineItem(
                        invoiceId = 0, position = 0, description = "Sägen vor Ort", quantity = 1.0, unit = "pauschal",
                        unitPriceNet = 15.0, taxRateType = de.chc.rechnung.data.TaxRateType.REDUCED
                    )
                )
            )
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        waitForText("TEST Maria Beispiel", substring = true)
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])
        waitForText("Sägen vor Ort", substring = true)
        waitForText("Als Artikel speichern")
        scrollTo(text("Als Artikel speichern"))
        shot("F07_04_freie_position", 1, text("Als Artikel speichern"))
        check(draftId > 0)
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class Feature07PriceMatrixShotTestPhone : Feature07PriceMatrixShotTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class Feature07UnitPickerShotTestPhone : Feature07UnitPickerShotTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class Feature07SaveLineAsProductShotTestPhone : Feature07SaveLineAsProductShotTest() { override val phonePrefix = true }
