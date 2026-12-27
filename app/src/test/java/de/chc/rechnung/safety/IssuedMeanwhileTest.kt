package de.chc.rechnung.safety

import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.input.Shortcut
import de.chc.rechnung.ui.input.ShortcutRegistry
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

/**
 * A draft lies open on one page and is issued on another. Whatever is tapped then on the open page: the app stays open, nothing is
 * overwritten or deleted. Changed there: a window says that the input is not stored, and it stays. Nothing changed: the issued invoice is
 * shown as it is. TEST data only.
 */
abstract class IssuedMeanwhile : OneTapOneRecord() {
    private val keys = ShortcutRegistry()
    private val opened = mutableListOf<Long>()
    private var left = 0

    protected fun key(s: Shortcut) { compose.runOnUiThread { keys.dispatch(s) }; settle() }

    private val finished = "Diese Rechnung wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."

    /** [draft] changes the stored draft before the form opens. */
    protected fun check(changed: Boolean = true, draft: (Long) -> Unit = {}, tap: () -> Unit) {
        seedVat(); val id = invoiceDraft(); draft(id)
        compose.setContent { CompositionLocalProvider(LocalShortcuts provides keys) { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = { left++ }, onPreview = { opened += it }) } } }
        waitFor(button("Rechnung abschließen (Nummer vergeben)"))
        if (changed) put("Menge", "5")
        runBlocking { app.invoiceRepository.finalize(id) }
        val before = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id) }
        if (changed) repeat(2) {
            tap(); waitForText(finished); assertEquals("said in the window, not in passing", null, ShadowToast.getTextOfLatestToast())
            oneTap(inDialog("OK")); settle(); assertEquals("the page stays", emptyList<Long>(), opened)
            compose.onNode(androidx.compose.ui.test.hasSetTextAction() and androidx.compose.ui.test.hasText("Menge") and androidx.compose.ui.test.hasText("5")).assertExists("the input stays")
        } else { tap(); settle(); assertEquals("the issued invoice opens once", listOf(id), opened) }
        if (!changed) assertEquals("Diese Rechnung ist schon abgeschlossen. Sie sehen sie jetzt so, wie sie abgeschlossen wurde.", ShadowToast.getTextOfLatestToast())
        assertEquals("as it was issued", before, runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id) })
        assertEquals(InvoiceStatus.FINALIZED, invoices().single().status)
        assertEquals("not left as if it were deleted", 0, left)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileSaveTest : IssuedMeanwhile() { @Test fun saveButton() = check { press("Änderungen speichern (noch keine Nummer)") } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileCtrlSTest : IssuedMeanwhile() { @Test fun ctrlS() = check { key(Shortcut.SAVE) } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhilePrintTest : IssuedMeanwhile() { @Test fun ctrlP() = check { key(Shortcut.PRINT) } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileDeleteTest : IssuedMeanwhile() {
    @Test fun delete() = check { press("Rechnung löschen"); val yes = inDialog("Rechnung löschen"); waitFor(yes); oneTap(yes) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileFinishTest : IssuedMeanwhile() {
    @Test fun finish() = check { press("Rechnung abschließen (Nummer vergeben)"); val yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileUnchangedTest : IssuedMeanwhile() {
    @Test fun saveButton() = check(changed = false) { press("Änderungen speichern (noch keine Nummer)") }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileUnchangedOldDraftTest : IssuedMeanwhile() {
    /** Everything that finishing moves or the form shows rounded: an older date, no date of supply, instalments, a long price, a discount, a blank text. None of it is input. */
    @Test fun finish() = check(changed = false, draft = { id -> runBlocking {
        val i = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.database.invoiceDao().upsert(i.invoice.copy(invoiceDate = java.time.LocalDate.now().minusDays(9), performanceDate = null, firstDueDate = null, paymentTermsDays = 21, installmentCount = 3, discountPercent = 5, introText = " "))
        app.database.invoiceLineItemDao().upsertAll(i.lineItems.map { it.copy(unitPriceNet = 8.40336134, quantity = 2.5) })
    } }) { press("Rechnung abschließen (Nummer vergeben)"); val yes = inDialog("Abschließen"); waitFor(yes); oneTap(yes) }
}
