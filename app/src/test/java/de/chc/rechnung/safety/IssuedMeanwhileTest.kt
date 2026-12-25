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
 * A draft lies open and changed on one page and is issued on another. Whatever is tapped then on the open page: the app stays open,
 * the issued invoice is shown as it is, nothing is overwritten or deleted. TEST data only.
 */
abstract class IssuedMeanwhile : OneTapOneRecord() {
    private val keys = ShortcutRegistry()
    private val opened = mutableListOf<Long>()
    private var left = 0

    protected fun key(s: Shortcut) { compose.runOnUiThread { keys.dispatch(s) }; settle() }

    protected fun check(tap: () -> Unit) {
        seedVat(); val id = invoiceDraft()
        compose.setContent { CompositionLocalProvider(LocalShortcuts provides keys) { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = { left++ }, onPreview = { opened += it }) } } }
        waitFor(button("Rechnung abschließen (Nummer vergeben)"))
        put("Menge", "5")
        runBlocking { app.invoiceRepository.finalize(id) }
        val before = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id) }
        tap(); settle()
        assertEquals("the issued invoice opens once", listOf(id), opened)
        assertEquals("Diese Rechnung ist schon abgeschlossen. Sie sehen sie jetzt so, wie sie abgeschlossen wurde.", ShadowToast.getTextOfLatestToast())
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
