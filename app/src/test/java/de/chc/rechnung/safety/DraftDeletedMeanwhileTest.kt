package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.input.Shortcut
import de.chc.rechnung.ui.input.ShortcutRegistry
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.ui.ZeitenScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * A draft invoice or offer is open in a form and deleted in another place meanwhile: it stays deleted, the page and the input stay, and no
 * number is used. The same for an offer that is finished meanwhile: it stays as it was finished. A new draft, and those Kontor makes itself, are never refused. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class DraftDeletedMeanwhileTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val stays = "wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val invoiceGone = "Diese Rechnung $stays"; private val offerGone = "Dieses Angebot $stays"
    private val day = LocalDate.of(2026, 12, 1)
    private val keys = ShortcutRegistry()
    private var customer = 0L; private var done = 0; private var opened = 0; private var visit by mutableStateOf(1)

    @Before fun seed() {
        Unfinished.clearAll(app)
        customer = runBlocking { GuideSeed.base(app)
            app.database.customerDao().upsert(Customer(name = "TEST Kunde", customerNumber = "T-${System.nanoTime()}", street = "TEST Weg", houseNumber = "1", postalCode = "29999", city = "Musterdorf")) }
    }
    @After fun clear() = Unfinished.clearAll(app)

    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); c() }
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, substring = part)).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { until { there(t) }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun shortcut(s: Shortcut) { compose.runOnUiThread { assertTrue(keys.dispatch(s)) }; compose.waitForIdle() }
    private fun form(type: String, id: Long, exists: suspend (Long) -> Boolean, content: @Composable () -> Unit) {
        compose.setContent { RechnungTheme { CompositionLocalProvider(LocalShortcuts provides keys) {
            key(visit) { if (visit > 0) DraftScope(persistAs = type, recordId = id, storeKey = "v$visit", stillEditable = exists, content = content) } } } }
        until { there("TEST alt") }
    }
    private fun type(t: String) { compose.onNode(hasSetTextAction() and hasText("TEST alt")).let { it.performScrollTo(); it.performTextReplacement(t) }; compose.waitForIdle() }

    private fun invoiceDraft() = runBlocking { val r = app.invoiceRepository; val id = GuideSeed.draft(app, customer, qty = 2.0)
        r.getInvoiceWithLineItems(id)!!.let { r.saveDraft(it.invoice.copy(notes = "TEST alt"), it.lineItems) } }
    private fun offerDraft() = runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(customer, day).copy(notes = "TEST alt"), lines) }
    private val lines = listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))
    private fun invoices() = runBlocking { app.database.invoiceDao().getAll().map { it.id } }
    private fun offers() = runBlocking { app.database.offerDao().getAll().map { it.id } }
    private fun numbers() = runBlocking { app.invoiceRepository.previewNextNumber() }

    private fun invoice(typed: Boolean = true, act: () -> Unit) {
        val id = invoiceDraft()
        form("invoice", id, { app.database.invoiceDao().getById(it)?.status == InvoiceStatus.DRAFT }) { InvoiceEditorScreen(id, { done++ }, { opened++ }) }
        if (typed) type("TEST neu")
        runBlocking { app.invoiceRepository.deleteDraft(app.database.invoiceDao().getById(id)!!) }
        refused(invoiceGone, typed, ::invoices, act)
    }
    private fun offer(typed: Boolean = true, act: () -> Unit) {
        val id = offerDraft()
        form("offer", id, { app.database.offerDao().getById(it)?.isDraft == true }) { OfferEditorScreen(id, { done++ }, { opened++ }, { opened++ }) }
        if (typed) type("TEST neu")
        runBlocking { app.offerRepository.deleteDraft(id) }
        refused(offerGone, typed, ::offers, act)
    }
    private fun refused(gone: String, typed: Boolean, stored: () -> List<Long>, act: () -> Unit) {
        val before = stored(); val number = numbers()
        repeat(2) {
            act(); until { there(gone) || stored() != before || done + opened > 0 }
            assertEquals("deleted stays deleted", before, stored())
            assertTrue("can be read where the user is", compose.onNodeWithText(gone).isDisplayed())
            tap("OK"); assertFalse(there(gone)); assertTrue("the input stays", there(if (typed) "TEST neu" else "TEST alt"))
            assertEquals("the page stays", 0, done + opened); assertNull("nothing is handed on", Shadows.shadowOf(compose.activity).nextStartedActivity)
        }
        assertEquals("no number used", number, numbers())
        visit = 0; compose.waitForIdle(); visit = 2; compose.waitForIdle(); assertFalse("not offered again", there("Weiter bearbeiten"))
    }
    private val save = "Änderungen speichern (noch keine Nummer)"

    @Test fun invoiceForm() = invoice { tap(save) }
    @Test fun invoiceNothingTyped() = invoice(typed = false) { tap(save) }
    @Test fun invoiceKeyboard() = invoice { shortcut(Shortcut.SAVE) }
    @Test fun invoicePrintKey() = invoice { shortcut(Shortcut.PRINT) }
    @Test fun invoiceFinished() = invoice { tap("Rechnung abschließen (Nummer vergeben)"); tap("Abschließen") }
    @Test fun offerForm() = offer { tap(save) }
    @Test fun offerNothingTyped() = offer(typed = false) { tap(save) }
    @Test fun offerKeyboard() = offer { shortcut(Shortcut.SAVE) }
    @Test fun offerFinished() = offer { tap("Angebot abschließen"); tap("Abschließen") }
    @Test fun offerShared() = offer { tap("Teilen") }
    @Test fun offerPrinted() = offer { tap("Drucken") }
    @Test fun offerToFile() = offer { tap("PDF speichern") }

    // The offer is finished in another place meanwhile.
    private val finished = "Dieses Angebot wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private fun finishedOffer(): Long {
        val id = offerDraft()
        form("offer", id, { app.database.offerDao().getById(it)?.isDraft == true }) { OfferEditorScreen(id, { done++ }, { opened++ }, { opened++ }) }
        type("TEST neu")
        runBlocking { app.offerRepository.finalize(id) }; return id
    }
    private fun offerLocked(act: () -> Unit) {
        val id = finishedOffer(); val before = runBlocking { app.offerRepository.getOfferWithLineItems(id) }; val all = offers()
        repeat(2) {
            act(); until { there(finished) }; assertTrue(compose.onNodeWithText(finished).isDisplayed())
            tap("OK"); assertFalse(there(finished)); assertTrue("the input stays", there("TEST neu")); assertEquals("the page stays", 0, done + opened)
            assertNull("nothing is handed on", Shadows.shadowOf(compose.activity).nextStartedActivity)
        }
        assertEquals("as it was finished", before, runBlocking { app.offerRepository.getOfferWithLineItems(id) }); assertEquals(all, offers())
        visit = 0; compose.waitForIdle(); visit = 2; until { there(before!!.offer.offerNumber!!, part = true) }; assertFalse("not offered again", there("Weiter bearbeiten"))
    }
    @Test fun finishedThenSaved() = offerLocked { tap(save) }
    @Test fun finishedThenKeyboard() = offerLocked { shortcut(Shortcut.SAVE) }
    @Test fun finishedThenFinished() = offerLocked { tap("Angebot abschließen"); tap("Abschließen") }
    @Test fun finishedThenShared() = offerLocked { tap("Teilen") }
    @Test fun finishedThenPrinted() = offerLocked { tap("Drucken") }
    @Test fun finishedThenToFile() = offerLocked { tap("PDF speichern") }
    @Test fun finishedThenDeleted() = offerLocked { tap("Angebot löschen"); compose.onAllNodes(hasText("Angebot löschen")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }; compose.waitForIdle() }
    /** Nothing typed, or „Abschließen“ tapped twice: nothing is lost and nothing is refused, the page shows the finished offer. */
    @Test fun finishedNothingTyped() {
        for (act in listOf({ shortcut(Shortcut.SAVE) }, { tap("Angebot abschließen"); tap("Abschließen") })) {
            org.robolectric.shadows.ShadowToast.reset()
            val id = offerDraft(); form2(id); runBlocking { app.offerRepository.finalize(id) }; val before = runBlocking { app.offerRepository.getOfferWithLineItems(id)!! }
            act(); until { there(before.offer.offerNumber!!, part = true) }; assertFalse(there(finished)); assertFalse(there(save))
            assertNull("no message of a failure", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
            assertEquals(before, runBlocking { app.offerRepository.getOfferWithLineItems(id) })
        }
    }
    private var second by mutableStateOf(0L)
    private fun form2(id: Long) {
        if (second == 0L) { second = id; compose.setContent { RechnungTheme { CompositionLocalProvider(LocalShortcuts provides keys) { key(second) { OfferEditorScreen(second, { done++ }, { opened++ }, { opened++ }) } } } } }
        else second = id
        until { there(save) && there("TEST alt") }
    }

    /** Never refused: new, saved again, the same form sent twice, a copy, and the drafts Kontor makes and takes back with the steps of an order. */
    @Test fun everythingElseIsSaved() = runBlocking<Unit> {
        val r = app.invoiceRepository; val id = invoiceDraft(); val stored = r.getInvoiceWithLineItems(id)!!
        repeat(2) { assertEquals(id, r.saveDraft(stored.invoice.copy(notes = "TEST neu"), stored.lineItems)) }
        val new = stored.invoice.copy(id = 0); val sent = r.saveDraft(new, stored.lineItems, "TEST-Formular")
        assertEquals("sent twice", sent, r.saveDraft(new, stored.lineItems, "TEST-Formular")); assertTrue(sent > id)
        r.deleteDraft(stored.invoice); assertTrue("deleted: a new one is a new one", r.saveDraft(new, stored.lineItems) > sent)
        val issued = r.finalize(sent); assertEquals("finished meanwhile: comes back as it is", sent, r.saveDraft(new.copy(notes = "TEST spät"), stored.lineItems, "TEST-Formular"))
        assertEquals(issued, app.database.invoiceDao().getById(sent))
        val o = app.offerRepository; val offer = offerDraft(); val kept = o.getOfferWithLineItems(offer)!!
        repeat(2) { assertEquals(offer, o.saveDraft(kept.offer.copy(notes = "TEST neu"), kept.lineItems)) }
        val copy = o.duplicateAsDraft(offer); o.deleteDraft(offer); assertTrue(o.saveDraft(kept.offer.copy(id = 0), kept.lineItems) > copy)
        val q = app.orderRepository; val order = order(); q.markStages(order, bestaetigtAt = day)
        val first = q.getOrderWithLineItems(order)!!.order.invoiceId!!; assertTrue(first in invoices())
        val next = q.cancelAndCopy(order).newOrderId; assertFalse("taken back with the order", first in invoices())
        q.markStages(next, bestaetigtAt = day); assertTrue(q.getOrderWithLineItems(next)!!.order.invoiceId!! in invoices())
    }
    private fun order() = runBlocking { app.orderRepository.save(Order(customerId = customer, notes = "TEST alt"),
        listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Arbeit", quantity = 2.0, unit = "Std.", unitPriceNet = 50.0, taxRateType = TaxRateType.STANDARD))) }

    /** The list of hours has not heard of it yet (written past Room's own notice, as from another app). */
    private fun hours(change: String) {
        app.database.openHelper.writableDatabase.run { execSQL("DELETE FROM orders"); execSQL("DELETE FROM offers") } // of the other tests
        val id = order(); val before = runBlocking { app.database.projectDao().getAll().size }
        compose.setContent { RechnungTheme { ZeitenScreen({ done++ }, { opened++ }, {}, {}) } }
        until { there("Projekt anlegen") }
        val tapped = compose.onNodeWithText("Projekt anlegen").performScrollTo().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        // In one go: the list renews itself at once, and then the card is gone before the tap.
        compose.runOnUiThread { app.database.openHelper.writableDatabase.execSQL("$change WHERE id = $id"); tapped() }; compose.waitForIdle()
        repeat(20) { Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) }
        assertEquals("no project", before, runBlocking { app.database.projectDao().getAll().size }); assertEquals("the page stays", 0, done + opened)
    }
    @Test fun hoursOfADeletedOrder() = hours("DELETE FROM orders")
    @Test fun hoursOfACancelledOrder() = hours("UPDATE orders SET cancelledAt = 20789")
}
