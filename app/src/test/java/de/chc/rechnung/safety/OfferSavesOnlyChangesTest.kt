package de.chc.rechnung.safety

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.*
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 773: the offer form saves only what the user has changed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OfferSavesOnlyChangesTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val line = OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "RM", unitPriceNet = 90.0, taxRateType = TaxRateType.REDUCED)
    private fun new() = runBlocking {
        GuideSeed.base(app)
        app.offerRepository.saveDraft(Offer(customerId = app.database.customerDao().upsert(Customer(name = "TEST Kunde")), notes = "TEST alt"), listOf(line))
    }
    private fun now(id: Long) = runBlocking { app.offerRepository.getOfferWithLineItems(id)!!.let { OfferRecord(it.offer, it.lineItems) } }
    private fun save(from: OfferRecord, o: Offer, l: List<OfferLineItem>, a: Map<String, ClashAnswer> = emptyMap()) = runBlocking {
        val v = OfferParts.all(true).valuesOf(from)
        try { app.offerRepository.saveDraft(o, l, edit = FormEdit(FormStart(v, v), a, true)); emptyList() } catch (e: NeedsAnswer) { e.clashes }
    }
    private fun elsewhere(id: Long, change: (OfferRecord) -> OfferRecord) = runBlocking { change(now(id)).let { app.offerRepository.saveDraft(it.offer, it.lines) } }

    @Test fun positionsChangedElsewhereStay() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 5.0), line.copy(description = "TEST Eiche"))) }
        assertTrue(save(opened, opened.offer.copy(notes = "TEST neu"), opened.lines).isEmpty())
        assertEquals("TEST neu", now(id).offer.notes); assertEquals(listOf(5.0, 2.0), now(id).lines.map { it.quantity })
    }
    @Test fun bothChangedPositionsShowsLinesAndTotal() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(unitPriceNet = 95.0))) }
        val mine = listOf(line.copy(quantity = 3.0))
        val c = save(opened, opened.offer, mine).single()
        fun String.plain() = replace('\u00a0', ' ')
        assertEquals("2 RM TEST Buche zu 95,00 €\nGesamt: 190,00 €", c.stored.plain()); assertEquals("3 RM TEST Buche zu 90,00 €\nGesamt: 270,00 €", c.entered.plain())
        assertEquals("nothing written", 95.0, now(id).lines.single().unitPriceNet, 0.0)
        assertTrue(save(opened, opened.offer, mine, mapOf(c.key to ClashAnswer(c.storedValue, false))).isEmpty()); assertEquals(95.0, now(id).lines.single().unitPriceNet, 0.0)
        assertTrue(save(opened, opened.offer, mine, mapOf(c.key to ClashAnswer(c.storedValue, true))).isEmpty()); assertEquals(3.0, now(id).lines.single().quantity, 0.0)
    }
    /** Columns no form writes have their own ways; every other one is in a part. */
    @Test fun everyColumnIsInAPart() {
        val d = LocalDate.of(2026, 1, 1); val e = d.plusDays(1)
        val a = Offer(customerId = 1, offerDate = d, validUntil = d)
        val b = Offer(customerId = 2, offerDate = e, validUntil = e, introText = "b", closingText = "b", notes = "b", deliveryAddressEnabled = true, deliveryName = "b", deliveryStreet = "b",
            deliveryHouseNumber = "b", deliveryPostalCode = "b", deliveryCity = "b", deliveryPostalConfirmed = "b", offerNumber = "b", offerYear = 2, offerSeq = 2, numberSeries = "b", acceptedAt = d,
            rejectedAt = d, invoiceId = 2, kleinunternehmerAtIssue = true, internalNote = "b", internalNoteRev = 2, internalNoteChangedAt = 2, internalNoteChangedBy = "b", orderId = 2)
        val fields = Offer::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals("the two differ everywhere", listOf("id"), fields.filter { it.get(a) == it.get(b) }.map { it.name })
        var r = OfferRecord(a, emptyList()); OfferParts.all(true).forEach { r = it.take(r, OfferRecord(b, listOf(line))) }
        assertEquals(setOf("offerNumber", "offerYear", "offerSeq", "numberSeries", "acceptedAt", "rejectedAt", "invoiceId", "kleinunternehmerAtIssue",
            "internalNote", "internalNoteRev", "internalNoteChangedAt", "internalNoteChangedBy", "orderId"), fields.filter { it.get(r.offer) != it.get(b) }.map { it.name }.toSet())
        assertEquals(listOf(line), r.lines)
    }

    private var open by mutableStateOf(true)
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().isNotEmpty()
    private fun wait(t: String, part: Boolean = false) = compose.waitUntil(30_000) { there(t, part) }
    private fun note(t: String) { compose.onNode(hasSetTextAction() and hasText("Bedingungen / Hinweise")).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun show(id: Long) { compose.setContent { RechnungTheme { if (open) OfferEditorScreen(id, onDone = { open = false }, onOpenInvoice = {}, onOpenOffer = {}) } }; wait("TEST alt") }

    @Test fun formAsksAndStoresTheAnswer() {
        val id = new(); show(id); note("TEST von hier")
        elsewhere(id) { it.copy(offer = it.offer.copy(notes = "TEST von dort"), lines = listOf(line.copy(quantity = 7.0))) }
        compose.onNode(hasText("Änderungen speichern (noch keine Nummer)")).performScrollTo().performClick(); wait("Inzwischen geändert")
        assertEquals("TEST von dort", now(id).offer.notes)
        compose.onNode(hasText("Ihre Eingabe: TEST von hier", true)).performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        compose.waitUntil(30_000) { !there("Bedingungen / Hinweise") }
        assertEquals("TEST von hier" to 7.0, now(id).let { it.offer.notes to it.lines.single().quantity })
    }

    /** Positions changed elsewhere, then „abschließen“: not before the user has seen them. */
    @Test fun nothingFinalWithUnseenContent() {
        val id = new(); show(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 7.0))) }
        confirm(); compose.waitUntil(30_000) { there("7", true) && compose.onAllNodes(hasSetTextAction() and hasText("7", true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("no number yet", null, now(id).offer.offerNumber)
        confirm(); compose.waitUntil(30_000) { there("Bedingungen / Hinweise", true); now(id).offer.offerNumber != null }
        assertEquals(7.0, now(id).lines.single().quantity, 0.0)
    }
    /** More decimals than the form shows are nothing new from elsewhere: it finishes at the first tap. */
    @Test fun moreDecimalsThanShownDoNotStop() {
        val id = new(); elsewhere(id) { it.copy(lines = listOf(line.copy(unitPriceNet = 90.123456))) }; show(id)
        confirm(); compose.waitUntil(30_000) { compose.waitForIdle(); now(id).offer.offerNumber != null }
        assertEquals("stored as read", 90.1235, now(id).lines.single().unitPriceNet, 0.0)
    }
    private fun confirm() {
        compose.onNode(hasText("Angebot abschließen")).performScrollTo().performClick(); wait("Abschließen")
        compose.onAllNodes(hasText("Abschließen")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }; compose.waitForIdle()
    }
}
