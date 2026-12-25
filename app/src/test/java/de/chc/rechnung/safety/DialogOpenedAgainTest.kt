package de.chc.rechnung.safety

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.ReminderCard
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The page is left while its dialog stores and opened again before that has ended; the same dialog is opened and tapped again:
 * stored once, and the dialog closes with that save. A second one on purpose afterwards is a second one. TEST data only.
 */
abstract class DialogOpenedAgain : OneTapOneRecord() {
    protected val there = mutableStateOf(true)

    /** Taps [yes], rebuilds the page, opens the dialog again with [open] and taps again if that is possible. */
    protected fun tapRebuildTap(open: () -> Unit, yes: SemanticsMatcher) {
        open(); waitFor(yes)
        whileBusy {
            oneTap(yes); redraw()
            compose.runOnUiThread { there.value = false }; redraw(); compose.runOnUiThread { there.value = true }; redraw()
            open(); redraw()
            val again = compose.onAllNodes(yes).fetchSemanticsNodes().firstOrNull()
            val usable = again != null && SemanticsProperties.Disabled !in again.config
            println("USABLE AGAIN: $usable")
            if (usable) { oneTap(yes); redraw() }
        }
        settle()
        assertEquals("the dialog has closed", 0, compose.onAllNodes(yes).fetchSemanticsNodes().size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ReminderDialogAgainTest : DialogOpenedAgain() {
    @Test fun oneLetterThenTheNext() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { if (there.value) ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {}) } }
        fun levels() = runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level }.sorted()
        val button = hasText("erstellen …", substring = true) and hasClickAction()
        val open = { waitFor(button); oneTap(button); redraw() }
        tapRebuildTap(open, inDialog("Erstellen"))
        assertEquals("one letter", listOf(1), levels())
        open(); waitFor(inDialog("Erstellen")); oneTap(inDialog("Erstellen")); settle()
        assertEquals("the next stage on purpose", listOf(1, 2), levels())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PaymentDialogAgainTest : DialogOpenedAgain() {
    @Test fun onePaymentThenAnEqualOne() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { if (there.value) InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        val yes = inDialog("Speichern")
        val button = hasText("+ Zahlung erfassen") and hasClickAction()
        openPayment(); type("Betrag (€)", "10")
        whileBusy {
            oneTap(yes); redraw()
            compose.runOnUiThread { there.value = false }; redraw(); compose.runOnUiThread { there.value = true }; redraw()
            if (compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty()) {
                oneTap(button); redraw()
                val again = compose.onAllNodes(yes).fetchSemanticsNodes().firstOrNull()
                val usable = again != null && SemanticsProperties.Disabled !in again.config
                println("USABLE AGAIN: $usable")
                if (usable) { type("Betrag (€)", "10"); oneTap(yes); redraw() }
            } else println("the page is not there again while the data is busy")
        }
        settle()
        assertEquals("one payment", listOf(10.0), payments(id))
        assertEquals("the dialog has closed", 0, compose.onAllNodes(yes).fetchSemanticsNodes().size)
        openPayment(); type("Betrag (€)", "10"); oneTap(yes); settle()
        assertEquals("the same amount again on purpose", listOf(10.0, 10.0), payments(id))
    }
}
