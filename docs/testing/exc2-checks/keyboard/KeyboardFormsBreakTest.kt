/* One test per class: the app keeps its database per process. TEST data only. */
package de.chc.rechnung.safety

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.keyboard
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Invoice, offer and order with six positions: typing in the last one with the keyboard open, on to the end, closed, turned, open again. */
@OptIn(ExperimentalTestApi::class)
abstract class KeyboardForms(private val large: Boolean, private val high: Int) : FinalInvoices() {
    @Suppress("UNCHECKED_CAST") private fun keyboard(dp: Int) = (compose as AndroidComposeTestRule<*, ComponentActivity>).keyboard(dp, barDp = 24)

    private fun ids(): Map<String, Long> = runBlocking {
        val n = 0 until 6
        mapOf("invoice" to app.invoiceRepository.saveDraft(Invoice(customerId = customer, templateId = db.invoiceTemplateDao().getDefault()!!.id, invoiceDate = LocalDate.now(), performanceDate = LocalDate.now(), firstDueDate = LocalDate.now().plusDays(14)), n.map { InvoiceLineItem(invoiceId = 0, position = it, description = "TEST Position $it", quantity = 1.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD) }),
            "offer" to app.offerRepository.saveDraft(app.offerRepository.newDraft(customer), n.map { OfferLineItem(offerId = 0, position = it, description = "TEST Position $it", quantity = 1.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD) }),
            "order" to app.orderRepository.save(Order(customerId = customer), n.map { OrderLineItem(orderId = 0, position = it, description = "TEST Position $it", quantity = 1.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD) }))
    }

    protected fun check() {
        begin(false); val all = ids(); val which = mutableStateOf("invoice"); val pages = StateRestorationTester(compose); val wrong = mutableListOf<String>()
        pages.setContent { val base = LocalDensity.current; CompositionLocalProvider(LocalDensity provides if (large) Density(base.density, 2f) else base) { RechnungTheme { key(which.value) { val id = all[which.value]!!
            DraftScope(persistAs = which.value, recordId = id, storeKey = which.value) { when (which.value) { "invoice" -> InvoiceEditorScreen(id, {}, {}); "offer" -> OfferEditorScreen(id, {}, {}, {}); else -> OrderEditorScreen(id, {}) } } } } } }
        for (form in all.keys) {
            compose.runOnIdle { which.value = form }; keyboard(0)
            val last = hasSetTextAction() and hasText("TEST Position 5", substring = true); waitFor(last); settle()
            val end = compose.onRoot().getUnclippedBoundsInRoot().bottom; val edge = end - high.dp
            fun must(what: String, ok: Boolean, seen: Any) { if (!ok) wrong += "$form, $what: $seen, keyboard from $edge" }
            fun ends() = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }.maxOf { with(it.layoutInfo.density) { it.boundsInRoot.bottom.toDp() } }
            val closed = end - ends()
            compose.onNode(last).performScrollTo().performClick(); keyboard(high)
            val typed = compose.onNode(last).getUnclippedBoundsInRoot(); must("the field typed in", typed.bottom <= edge + 1.dp && typed.top >= 0.dp, "$typed")
            // Typed bit by bit until the field has grown: how far below the edge does the line with the cursor end? The same with the keyboard as without one?
            val long = " mit einem langen Text, der über mehrere Zeilen geht, damit das Feld beim Tippen wächst und wächst"
            fun below(at: androidx.compose.ui.unit.Dp): Float { compose.onNode(last).performTextReplacement("TEST Position 5"); compose.waitForIdle()
                compose.onNode(hasSetTextAction() and hasText("TEST Position 0", substring = true)).performScrollTo(); compose.onNode(last).performScrollTo().performClick(); compose.onNode(last).performTextInputSelection(androidx.compose.ui.text.TextRange(15))
                long.chunked(5).forEach { compose.onNode(last).performTextInput(it); compose.waitForIdle() }; settle()
                assertEquals(true, compose.onNode(last).fetchSemanticsNode().config[SemanticsProperties.Focused]); return (compose.onNode(last).getUnclippedBoundsInRoot().bottom - at).value }
            val withKeyboard = below(edge); keyboard(0); val without = below(end - closed); keyboard(high)
            must("typing on in a growing field", withKeyboard <= without + 1f, "ends $withKeyboard dp below the edge, without a keyboard $without")
            val open = edge - ends(); must("a gap or a covered end between page and keyboard (closed $closed)", open >= (-1).dp && open <= 1.dp || open <= closed && open >= 0.dp, "$open")
            fun lowest() = compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollAction())).let { n -> val f = n.fetchSemanticsNodes(); f.indices.maxByOrNull { f[it].positionInRoot.y }!!.let { n[it] } }
            val button = lowest(); button.performScrollTo(); compose.waitForIdle(); val b = button.getUnclippedBoundsInRoot(); must("the last thing to tap", b.bottom <= edge + 1.dp && b.top >= 0.dp, "$b")
            keyboard(0); must("closed, the page ends as before", (end - ends() - closed).value.let { it in -1f..1f }, "${end - ends()}, before $closed")
            pages.emulateSavedInstanceStateRestore(); waitFor(last); keyboard(high); settle()
            must("turned, the text", compose.onNode(last).fetchSemanticsNode().config[SemanticsProperties.EditableText].text.let { it.startsWith("TEST Position 5 mit") && it.endsWith("wächst und wächst") }, "lost"); compose.onNode(last).performScrollTo()
            println("ZZ $form large=$large: keyboard from $edge, field $typed, grown field ends $withKeyboard dp below the keyboard edge, without a keyboard $without dp below the page edge, last button $b, page ends $open above the keyboard"); keyboard(0)
        }
        assertEquals("", wrong.joinToString("\n"))
    }
}
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE) class KeyboardFormsPhoneBreakTest : KeyboardForms(false, 300) { @Test fun forms() = check() }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE) class KeyboardFormsLargeBreakTest : KeyboardForms(true, 300) { @Test fun forms() = check() }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi") class KeyboardFormsTabletBreakTest : KeyboardForms(false, 380) { @Test fun forms() = check() }

/** Keyboard closed: pictures of whole pages into the folder KEYBOARD_PICTURES, to compare a run with and one without `AboveKeyboard`. */
abstract class KeyboardClosed(private val name: String) : de.chc.rechnung.guide.GuideHarness() {
    protected fun pictures() {
        seedBase(); startApp(); @Suppress("UNCHECKED_CAST") (compose as AndroidComposeTestRule<*, ComponentActivity>).keyboard(0, barDp = 24)
        fun shoot(step: String) { compose.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage(java.io.File(System.getenv("KEYBOARD_PICTURES"), "${name}_$step.png").apply { parentFile!!.mkdirs() }, com.github.takahirom.roborazzi.RoborazziOptions(taskType = com.github.takahirom.roborazzi.RoborazziTaskType.Record)) }
        shoot("start"); goTo("Kunden"); waitFor(hasContentDescription("Neuer Kunde")); shoot("list"); desc("Neuer Kunde").performClick(); waitFor(hasText("Notizen") and hasSetTextAction()); shoot("form")
    }
}
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE) class KeyboardClosedPhoneTest : KeyboardClosed("phone") { @Test fun shoot() = pictures() }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi") class KeyboardClosedTabletTest : KeyboardClosed("tablet") { @Test fun shoot() = pictures() }
