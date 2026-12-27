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

    /** [draft] changes the stored draft before the form opens, [first] is done in the form before the invoice is issued elsewhere. */
    protected fun check(changed: Boolean = true, draft: (Long) -> Unit = {}, first: () -> Unit = {}, tap: () -> Unit) {
        seedVat(); val id = invoiceDraft(); draft(id)
        compose.setContent { CompositionLocalProvider(LocalShortcuts provides keys) { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = { left++ }, onPreview = { opened += it }) } } }
        waitFor(button("Rechnung abschließen (Nummer vergeben)"))
        if (changed) put("Menge", "5")
        first(); ShadowToast.reset()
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

/** Finishing moves the date of the invoice to today and leaves the date of supply. A draft from yesterday that nobody changed is no lost input. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileFromYesterdayTest : IssuedMeanwhile() {
    @Test fun saveButton() = check(changed = false, draft = { yesterday(it, java.time.LocalDate.now().minusDays(1)) }) { press("Änderungen speichern (noch keine Nummer)") }
}

/** The same without a date of supply (made from an offer) and saved once in the form, which stores the date it shows. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class IssuedMeanwhileSavedBeforeTest : IssuedMeanwhile() {
    @Test fun saveButton() = check(changed = false, draft = { yesterday(it, null) }, first = { key(Shortcut.SAVE) }) { press("Änderungen speichern (noch keine Nummer)") }
}

private fun OneTapOneRecord.yesterday(id: Long, supply: java.time.LocalDate?) = runBlocking {
    val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<de.chc.rechnung.RechnungApp>(); val day = java.time.LocalDate.now().minusDays(1)
    app.database.invoiceDao().run { upsert(getById(id)!!.copy(invoiceDate = day, performanceDate = supply, firstDueDate = day.plusDays(14))) }
}

/** The date of supply in every combination: stored in the draft, changed or not in the form, the invoice finished today. An ordinary and a final invoice. */
@RunWith(AndroidJUnit4::class)
class SupplyDateOfAnIssuedInvoiceTest {
    @Test fun noticedWheneverItWasChanged() = runBlocking {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<de.chc.rechnung.RechnungApp>(); val db = app.database; val r = app.invoiceRepository
        de.chc.rechnung.guide.GuideSeed.base(app); val today = java.time.LocalDate.now()
        val c = de.chc.rechnung.guide.GuideSeed.addCustomer(app, de.chc.rechnung.guide.GuideSeed.TEST_MARIA.copy(customerNumber = "T-1")); val t = db.invoiceTemplateDao().getDefault()!!.id
        fun line(net: Double) = listOf(de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 1.0, unit = "Stück", unitPriceNet = net, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD))
        val new = de.chc.rechnung.data.Invoice(customerId = c, templateId = t); val wrong = mutableListOf<String>(); var tried = 0
        for (final in listOf(false, true)) for (ago in listOf(0L, 1L)) { val day = today.minusDays(ago); val days = listOf(today.minusDays(3), today.minusDays(1), today, today.plusDays(1))
            for (stored in days + null) {
                val base = new.copy(invoiceDate = day, performanceDate = stored, firstDueDate = day.plusDays(14)); var i = base; var l = line(500.0)
                if (final) {
                    val job = r.finalize(r.saveDraft(new.copy(invoiceKind = de.chc.rechnung.data.InvoiceKind.PARTIAL, advanceLabel = "TEST Bad"), line(100.0))).id
                    l = l + de.chc.rechnung.domain.AdvanceInvoices.deductionLines(db, de.chc.rechnung.domain.AdvanceInvoices.job(db, c, job)!!, 1)
                    i = i.copy(invoiceKind = de.chc.rechnung.data.InvoiceKind.FINAL, advanceLabel = "TEST Bad", advanceGroupId = job)
                }
                val id = r.saveDraft(i, l); r.finalize(id); val shown = stored ?: day; val issued = stored ?: today
                for (now in days) { tried++
                    // Typed exactly what the invoice has: nothing is lost.
                    val must = now != shown && now != issued; val got = r.differsFromIssued(id, i.copy(id = id, performanceDate = now), l, supplyOpen = stored == null)
                    if (got != must) wrong += "${if (final) "final" else "plain"}, draft of $day, supply ${stored ?: "none"}, form $now: ${if (got) "false window" else "NOT NOTICED"}"
                }
            }
        }
        assertEquals("of $tried", emptyList<String>(), wrong)
    }
}
