/* One test per class: each form writes to Kontor's data, and the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.safety

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.OfferRepository
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An offer page is one offer: two taps before the page is drawn again, or a second one while it is being stored, make no second one and no second number. */
abstract class OfferOneTap : OneTapOneRecord() {
    protected var done = 0
    protected fun offers() = runBlocking { app.database.offerDao().getAll() }
    protected fun line() = OfferLineItem(offerId = 0, position = 0, description = "TEST Frei", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD)
    protected fun customer() = runBlocking { app.database.customerDao().observeAll().first().first().id }

    /** A new offer, never stored, with one line. */
    protected fun newOffer() {
        seedVat(); page(0L)
        press("Kunde auswählen"); val m = hasText("Anna Krüger", substring = true) and hasClickAction()
        waitFor(m); oneTap(m); compose.waitForIdle(); press("Frei"); put("Beschreibung", "TEST Frei"); put("Menge", "2"); put("Preis netto", "10")
        assertEquals(0, offers().size)
    }
    protected fun storedOffer(): Long { seedVat(); val id = runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(customer()), listOf(line())) }; page(id); return id }
    private fun page(id: Long) = compose.setContent { RechnungTheme { OfferEditorScreen(id, { done++ }, {}, {}) } }

    /** One offer with its line, finished with one number, and the page shows it. */
    protected fun oneFinished() {
        val all = offers(); assertEquals("one offer", 1, all.size); assertEquals(1, all.single().offerSeq)
        assertNull("no message of a failure", toast()); waitFor(hasText(all.single().offerNumber!!, substring = true)); waitFor(button("In Rechnung umwandeln"))
        assertEquals(1, runBlocking { app.offerRepository.getOfferWithLineItems(all.single().id)!!.lineItems.size })
    }
    protected fun oneDraft() { assertEquals("one offer", listOf(true), offers().map { it.isDraft }) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferFinishTwoTapsTest : OfferOneTap() { @Test fun once() { newOffer(); press("Angebot abschließen"); twoTapsAtOnce(inDialog("Abschließen")); oneFinished() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferFinishSecondTapTest : OfferOneTap() { @Test fun once() { newOffer(); press("Angebot abschließen"); secondTapWhileSaving(inDialog("Abschließen")); oneFinished() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferPdfTwoTapsTest : OfferOneTap() { @Test fun once() { newOffer(); twoTapsAtOnce(button("PDF speichern")); oneDraft() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferShareTwoTapsTest : OfferOneTap() { @Test fun once() { newOffer(); twoTapsAtOnce(button("Teilen")); oneDraft() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferPrintTwoTapsTest : OfferOneTap() { @Test fun once() { newOffer(); twoTapsAtOnce(button("Drucken")); oneDraft() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewOfferPdfThenFinishTest : OfferOneTap() { @Test fun once() { newOffer(); whileBusy { oneTap(button("PDF speichern")); press("Angebot abschließen"); oneTap(inDialog("Abschließen")); redraw() }; settle()
        val all = offers(); assertEquals("one offer", 1, all.size); assertEquals(1, all.single().offerSeq) } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StoredOfferFinishTwoTapsTest : OfferOneTap() { @Test fun once() { storedOffer(); press("Angebot abschließen"); twoTapsAtOnce(inDialog("Abschließen")); oneFinished() } }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StoredOfferSaveTwoTapsTest : OfferOneTap() { @Test fun once() { storedOffer(); put("Menge", "3"); twoTapsAtOnce(button("Änderungen speichern (noch keine Nummer)")); oneDraft(); assertEquals("the page is left once", 1, done) } }

/** Sent again from the same form, also after Kontor was closed in the middle: the same offer. Another form with the same input is another offer. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class OfferFormKeyTest : OfferOneTap() {
    @Test fun once() = runBlocking<Unit> {
        seedVat(); val r = app.offerRepository; val o = r.newDraft(customer()); val l = listOf(line())
        val id = r.saveDraft(o, l, "TEST form"); assertEquals(id, r.saveDraft(o.copy(notes = "TEST neu"), l, "TEST form"))
        assertEquals("TEST neu", offers().single().notes); assertEquals(1, r.getOfferWithLineItems(id)!!.lineItems.size)
        r.finalize(id); val before = r.getOfferWithLineItems(id)
        assertEquals("nothing would be lost", id, r.saveDraft(o.copy(notes = "TEST neu"), l, "TEST form"))
        assertTrue(runCatching { r.saveDraft(o.copy(notes = "TEST anders"), l, "TEST form") }.exceptionOrNull() is OfferRepository.FinishedMeanwhile)
        assertEquals("as it was finished", before, r.getOfferWithLineItems(id)); assertEquals(1, offers().size)
        r.saveDraft(o, l, "TEST other form"); r.saveDraft(o, l); r.saveDraft(o, l); assertEquals(4, offers().size)
    }
}
