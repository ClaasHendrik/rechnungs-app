package de.chc.rechnung.round773

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.InvoiceParts
import de.chc.rechnung.domain.InvoiceRecord
import de.chc.rechnung.ui.components.ChangedMeanwhileDialog
import de.chc.rechnung.ui.components.Clash
import de.chc.rechnung.ui.components.merge
import de.chc.rechnung.ui.components.FormStart
import de.chc.rechnung.ui.screens.CustomerParts
import de.chc.rechnung.ui.screens.CustomerRecord
import de.chc.rechnung.ui.screens.ProductParts
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Pictures of the „Inzwischen geändert“ question (773) from the real part lists. TEST data only. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ChangedMeanwhileShots(private val device: String) {
    private val name = TestName()
    private val compose = createMainThreadComposeRule()
    /** The font size has to be set before the activity starts. */
    private val font = object : ExternalResource() {
        override fun before() { if (name.methodName.endsWith("Large")) RuntimeEnvironment.setFontScale(2.0f) }
    }
    @get:Rule val rules: RuleChain = RuleChain.outerRule(name).around(font).around(compose)

    private fun clashes(which: String): List<Clash> {
        val open = FormStart(null, null)
        return when (which) {
            "simple" -> {
                val stored = Product(name = "TEST Buche", unit = "RM", defaultUnitPriceNet = 95.0, defaultTaxRate = TaxRateType.REDUCED)
                ProductParts.all(false) { "" }.merge(open, stored.copy(defaultUnitPriceNet = 92.0), stored).clashes
            }
            "three" -> {
                val c = Customer(name = "TEST Familie Muster", email = "test.alt@example.org", phone = "0000 111111", street = "TEST-Weg", houseNumber = "1", postalCode = "00000", city = "TEST-Stadt")
                CustomerParts.all(false).merge(open,
                    CustomerRecord(c.copy(email = "test.neu@example.org", phone = "0000 222222", street = "TEST-Gasse", houseNumber = "7"), emptyList()),
                    CustomerRecord(c, emptyList())).clashes
            }
            else -> {
                fun line(i: Int, q: Double, d: String, price: Double) = InvoiceLineItem(invoiceId = 0, position = i, description = d, quantity = q, unit = "RM", unitPriceNet = price, taxRateType = TaxRateType.REDUCED)
                val names = listOf("TEST Buche", "TEST Eiche", "TEST Esche", "TEST Birke", "TEST Fichte", "TEST Anzündholz", "TEST Anfahrt", "TEST Stapeln")
                val stored = names.mapIndexed { i, n -> line(i, 2.0, n, 90.0 + i) }
                val mine = stored.map { if (it.position == 2) it.copy(quantity = 3.0) else if (it.position == 5) it.copy(unitPriceNet = 99.0) else it }
                val day = LocalDate.of(2027, 1, 2)
                val inv = Invoice(customerId = 1, templateId = 1, invoiceDate = day)
                InvoiceParts.all(false, details = { "33 cm, ofenfertig" }).merge(open,
                    InvoiceRecord(inv.copy(discountPercent = 5), mine), InvoiceRecord(inv, stored)).clashes
            }
        }
    }

    private fun show(which: String, file: String) {
        val list = clashes(which)
        compose.setContent { RechnungTheme { ChangedMeanwhileDialog(list, onBack = {}, onAnswered = {}) } }
        compose.waitForIdle()
        captureScreenRoboImage("build/guide-shots/773/$device-$file.png")
        if (which == "long") {
            compose.onNode(hasText("Ihre Eingabe:", substring = true) and isSelectable()).performScrollTo().performClick()
            compose.waitForIdle()
            captureScreenRoboImage("build/guide-shots/773/$device-$file-scrolled.png")
        }
    }

    /** Every line of both versions is laid out in full: wrapped, none cut off at the side or at the end. */
    private fun everyLineIsReadable() {
        val list = clashes("long")
        compose.setContent { RechnungTheme { ChangedMeanwhileDialog(list, onBack = {}, onAnswered = {}) } }
        listOf("Gespeichert: " to list.single().stored, "Ihre Eingabe: " to list.single().entered).forEach { (start, version) ->
            val node = compose.onNode(hasText(start, substring = true) and isSelectable()).performScrollTo().fetchSemanticsNode()
            val shown = node.config[SemanticsProperties.Text].joinToString { it.text }
            assertTrue(shown, shown.startsWith(start))
            version.lines().forEach { assertTrue(it, it in shown) }
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNode(hasText(start, substring = true) and isSelectable()).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val text = layouts.single()
            assertFalse("cut", text.hasVisualOverflow)
            assertEquals(shown.length, text.getLineEnd(text.lineCount - 1))
            assertTrue("marked", "≠" in shown)
        }
    }

    @Test fun everyLine() = everyLineIsReadable()
    @Test fun everyLineLarge() = everyLineIsReadable()

    @Test fun sameToRead() {
        val same = listOf(Clash("k", "Telefon", "0000 1", "0000 1", "x"))
        compose.setContent { RechnungTheme { ChangedMeanwhileDialog(same, onBack = {}, onAnswered = {}) } }
        compose.onNode(hasText("Beide Fassungen sehen hier gleich aus", substring = true)).assertExists()
    }

    private fun cardText(start: String) = compose.onNode(hasText(start, substring = true) and isSelectable()).performScrollTo()
        .fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }

    /** Notes are free text: no total is read out of them, no line moves, and an empty line gets no dot. */
    @Test fun freeTextStaysAsTyped() {
        val notes = listOf(Clash("notes", "Notizen", "TEST Holz\n\nGesamt: 12 Paletten", "TEST Holz\n\nGesamt: 14 Paletten", "x"))
        compose.setContent { RechnungTheme { ChangedMeanwhileDialog(notes, onBack = {}, onAnswered = {}) } }
        compose.onNode(hasText("Gesamtbetrag", substring = true)).assertDoesNotExist()
        assertEquals("Ihre Eingabe: \n•  TEST Holz\n\n≠  Gesamt: 14 Paletten", cardText("Ihre Eingabe: "))
    }

    /** The legend explains the sign only where the sign is. */
    @Test fun onlyTheOrderDiffers() {
        val swapped = listOf(Clash("lines", "Positionen", "TEST Buche\nTEST Eiche", "TEST Eiche\nTEST Buche", "x"))
        compose.setContent { RechnungTheme { ChangedMeanwhileDialog(swapped, onBack = {}, onAnswered = {}) } }
        compose.onNode(hasText("Nur die Reihenfolge ist anders.")).assertExists()
        compose.onNode(hasText("≠", substring = true)).assertDoesNotExist()
    }

    @Test fun simple() = show("simple", "simple")
    @Test fun long() = show("long", "long")
    @Test fun three() = show("three", "three")
    @Test fun simpleLarge() = show("simple", "simple-large")
    @Test fun longLarge() = show("long", "long-large")
    @Test fun threeLarge() = show("three", "three-large")
}

@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class ChangedMeanwhilePhoneShotsTest : ChangedMeanwhileShots("phone")
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w360dp-h740dp-night-xhdpi")
class ChangedMeanwhilePhoneDarkShotsTest : ChangedMeanwhileShots("phone-dark")
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w800dp-h1280dp-xhdpi")
class ChangedMeanwhileTabletShotsTest : ChangedMeanwhileShots("tablet-up")
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w800dp-h1280dp-night-xhdpi")
class ChangedMeanwhileTabletDarkShotsTest : ChangedMeanwhileShots("tablet-up-dark")
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
class ChangedMeanwhileWideShotsTest : ChangedMeanwhileShots("tablet-wide")
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w1280dp-h800dp-land-night-xhdpi")
class ChangedMeanwhileWideDarkShotsTest : ChangedMeanwhileShots("tablet-wide-dark")
