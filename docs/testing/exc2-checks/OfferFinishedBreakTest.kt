package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.OfferRepository
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/** Check of dd441192 and 89269b55: a change is never called „nothing changed“, two quick taps, and drafts Kontor makes itself. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
open class OfferFinishedBreakTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val offers get() = app.offerRepository
    private val finished = "Dieses Angebot wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val day = LocalDate.of(2026, 12, 1)
    private var customer = 0L; private var other = 0L; private val name = "TEST Kunde ${System.nanoTime()}"
    private fun person(n: String) = Customer(name = n, customerNumber = "T-${System.nanoTime()}", street = "TEST Weg", houseNumber = "1", postalCode = "29999", city = "Musterdorf")

    @Before fun seed() = runBlocking {
        Unfinished.clearAll(app); GuideSeed.base(app); ShadowToast.reset()
        customer = app.database.customerDao().upsert(person(name)); other = app.database.customerDao().upsert(person("TEST Andere ${System.nanoTime()}"))
    }
    @After fun clear() = Unfinished.clearAll(app)

    private fun features(vararg v: Pair<Long, AttributeValue>) = AttributeJson.encode(mapOf(*v))
    private val feature = features(1L to AttributeValue.SelectOption(2), 2L to AttributeValue.Number(33.0), 3L to AttributeValue.Text("TEST"))
    private fun line(d: String, q: Double, p: Double, u: String = "Ster", f: String = "{}") = OfferLineItem(offerId = 0, position = 0, description = d, quantity = q, unit = u, unitPriceNet = p, taxRateType = TaxRateType.REDUCED, attributeValuesJson = f)
    private val lines = listOf(line("TEST Buche", 3.0, 110.0, f = feature), line("TEST Buche", 3.0, 110.0), line("TEST Eiche", 2.125, 0.3333))
    private suspend fun rich() = offers.newDraft(customer, day).copy(introText = "TEST vor", closingText = "TEST nach", notes = "TEST alt", deliveryAddressEnabled = true, deliveryName = "TEST Lager",
        deliveryStreet = "TEST Gasse", deliveryHouseNumber = "2", deliveryPostalCode = "24937", deliveryCity = "Flensburg")

    /** Every value of the offer and of a line, each changed alone, on an offer finished meanwhile. */
    @Test fun eachValueAlone() = runBlocking<Unit> {
        val id = offers.saveDraft(rich(), lines); val form = offers.getOfferWithLineItems(id)!!; val o = form.offer; val l = form.lineItems.sortedBy { it.position }
        offers.finalize(id); val before = offers.getOfferWithLineItems(id)
        suspend fun ask(offer: Offer, items: List<OfferLineItem>) = runCatching { offers.saveDraft(offer, items) }.let { r -> if (r.getOrNull() == id) "same" else if (r.exceptionOrNull() is OfferRepository.FinishedMeanwhile) "refused" else "$r" }
        assertEquals("same", ask(o, l)); assertEquals("same", ask(o, l.map { it.copy(id = 0, offerId = 0) }))
        val changed = linkedMapOf(
            "customerId" to o.copy(customerId = other), "offerDate" to o.copy(offerDate = o.offerDate.plusDays(1)), "validUntil" to o.copy(validUntil = o.validUntil.plusDays(1)),
            "introText" to o.copy(introText = "TEST vor "), "closingText" to o.copy(closingText = ""), "notes" to o.copy(notes = "TEST alt\n"), "deliveryAddressEnabled" to o.copy(deliveryAddressEnabled = false),
            "deliveryName" to o.copy(deliveryName = "x"), "deliveryStreet" to o.copy(deliveryStreet = "x"), "deliveryHouseNumber" to o.copy(deliveryHouseNumber = "2a"), "deliveryPostalCode" to o.copy(deliveryPostalCode = "24939"),
            "deliveryCity" to o.copy(deliveryCity = "x"), "deliveryPostalConfirmed" to o.copy(deliveryPostalConfirmed = "x"), "internalNote" to o.copy(internalNote = "x"),
            "both dates by the same days" to o.copy(offerDate = o.offerDate.plusDays(9), validUntil = o.validUntil.plusDays(9)))
        // What the form cannot change: given by the number, the steps after it, or kept by the database.
        val notInTheForm = setOf("id", "offerNumber", "offerYear", "offerSeq", "numberSeries", "acceptedAt", "rejectedAt", "invoiceId", "kleinunternehmerAtIssue", "internalNoteRev", "internalNoteChangedAt", "internalNoteChangedBy", "orderId")
        val fields = Offer::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.map { it.name }.toSet()
        assertEquals("every value is asked", fields - notInTheForm, changed.keys - "both dates by the same days")
        val x = l[0]; fun with(n: OfferLineItem) = listOf(n) + l.drop(1)
        val items = linkedMapOf("description" to with(x.copy(description = "TEST Buche ")), "quantity" to with(x.copy(quantity = 3.001)), "unit" to with(x.copy(unit = "RM")), "unitPriceNet" to with(x.copy(unitPriceNet = 110.0001)),
            "taxRateType" to with(x.copy(taxRateType = TaxRateType.STANDARD)), "sourceProductId" to with(x.copy(sourceProductId = 1)),
            "feature removed" to with(x.copy(attributeValuesJson = features(1L to AttributeValue.SelectOption(2), 2L to AttributeValue.Number(33.0)))), "feature option" to with(x.copy(attributeValuesJson = features(1L to AttributeValue.SelectOption(3), 2L to AttributeValue.Number(33.0), 3L to AttributeValue.Text("TEST")))),
            "feature number" to with(x.copy(attributeValuesJson = features(1L to AttributeValue.SelectOption(2), 2L to AttributeValue.Number(33.5), 3L to AttributeValue.Text("TEST")))), "feature text" to with(x.copy(attributeValuesJson = features(1L to AttributeValue.SelectOption(2), 2L to AttributeValue.Number(33.0), 3L to AttributeValue.Text("")))),
            "two equal but for the feature, swapped" to listOf(l[1], l[0], l[2]), "last two swapped" to listOf(l[0], l[2], l[1]), "one less" to l.drop(1), "one more" to l + l[2], "none" to emptyList())
        val said = changed.mapValues { ask(it.value, l) } + items.mapValues { ask(o, it.value) }
        println("ZZ NOT CALLED A CHANGE: ${said.filterValues { it != "refused" }}")
        assertEquals("only written differently", "same", ask(o, with(x.copy(attributeValuesJson = features(3L to AttributeValue.Text("TEST"), 2L to AttributeValue.Number(33.0), 1L to AttributeValue.SelectOption(2))))))
        assertEquals(setOf("deliveryPostalConfirmed", "internalNote", "both dates by the same days"), said.filterValues { it == "same" }.keys); assertEquals(emptyMap<String, String>(), said.filterValues { it != "same" && it != "refused" })
        assertEquals("nothing written", before, offers.getOfferWithLineItems(id))
        // Accepted and made into an order since: the same answers.
        offers.markAccepted(id); offers.convertToOrder(id); assertEquals("same", ask(o, l)); assertEquals("refused", ask(o.copy(notes = "x"), l))
    }

    private fun idle() = Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { idle(); c() }
    private fun pause(ms: Long = 1200) { val end = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < end) { idle(); compose.waitForIdle(); Thread.sleep(20) } }
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, substring = part)).fetchSemanticsNodes().isNotEmpty()
    private fun last(m: SemanticsMatcher) = compose.onAllNodes(m).let { it[it.fetchSemanticsNodes().size - 1] }
    private fun tap(t: String) { until { there(t) }; last(hasText(t) and hasClickAction()).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    /** Two taps before the page is drawn again. */
    private fun twice(t: String) { until { there(t) }; val a = last(hasText(t) and hasClickAction()).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!; compose.runOnUiThread { a(); a() }; pause() }
    private fun put(label: String, v: String) { last(hasSetTextAction() and hasText(label, substring = true)).let { it.performScrollTo(); it.performTextReplacement(v) }; compose.waitForIdle() }
    private fun stored() = runBlocking { app.database.offerDao().getAll() }
    private var done = 0
    private fun page(id: Long) { compose.setContent { RechnungTheme { OfferEditorScreen(id, { done++ }, {}, {}) } }; until { there(if (id == 0L) "Kunde auswählen" else "Angebot abschließen") } }
    private fun fillNew() { tap("Kunde auswählen"); until { there(name, true) }; last(hasText(name, substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick); until { there("PDF speichern") || !there("Kunde auswählen") }; tap("Frei"); put("Beschreibung", "TEST Frei"); put("Menge", "2"); put("Preis", "10")
    }
    private fun next() = runBlocking { app.database.offerDao().maxSeqAll("") ?: 0 }

    /** Numbers and texts that the page shows rounded or written differently: opened, finished elsewhere, nothing typed. */
    @Test fun oddValuesUntouched() {
        val odd = listOf(line("  TEST mit Rand \n", 1234.5, 1234567.89, f = feature), line("TEST", 0.125, 0.0001), line("TEST", 1.0E7, 0.3333), line("", 0.0, 0.0), line("TEST Rabatt", 1.0, -25.5))
        val id = runBlocking { offers.saveDraft(rich().copy(introText = " a\n\nb "), odd) }; page(id); runBlocking { offers.finalize(id) }; val before = runBlocking { offers.getOfferWithLineItems(id)!! }
        tap("Änderungen speichern (noch keine Nummer)"); pause(); println("ZZ odd values: window ${there(finished)}, toast ${ShadowToast.getTextOfLatestToast()}, done $done")
        assertEquals("no window", false, there(finished)); assertEquals(before, runBlocking { offers.getOfferWithLineItems(id) })
    }
    @Test fun finishedTwiceAtOnce() {
        val id = runBlocking { offers.saveDraft(rich(), lines) }; val n = stored().size; val seq = next(); page(id); put("Bedingungen", "TEST neu"); tap("Angebot abschließen"); twice("Abschließen")
        val o = runBlocking { offers.getOfferWithLineItems(id)!!.offer }
        println("ZZ STORED OFFER FINISHED TWICE: rows +${stored().size - n}, numbers +${next() - seq}, toast ${ShadowToast.getTextOfLatestToast()}"); assertEquals("TEST neu", o.notes); assertEquals(n, stored().size); assertEquals(seq + 1, next()); assertEquals(seq + 1, o.offerSeq)
    }
    @Test fun newOfferFinishedTwiceAtOnce() { page(0L); fillNew(); val n = stored().size; val seq = next(); tap("Angebot abschließen"); twice("Abschließen"); println("ZZ NEW OFFER FINISHED TWICE: rows +${stored().size - n}, numbers +${next() - seq}, toast ${ShadowToast.getTextOfLatestToast()}") }
    @Test fun newOfferSharedTwiceAtOnce() { page(0L); fillNew(); val n = stored().size; twice("PDF speichern"); println("ZZ NEW OFFER SAVED AS PDF TWICE: rows +${stored().size - n}") }
    /** Two real touches of a finger, one after the other. */
    @Test fun newOfferTouchedTwice() { page(0L); fillNew(); val n = stored().size; until { there("PDF speichern") }; val b = last(hasText("PDF speichern") and hasClickAction()); b.performScrollTo(); b.performClick(); b.performClick(); pause(); println("ZZ NEW OFFER, TWO TOUCHES: rows +${stored().size - n}") }

    @Test fun manyFinishAtTheSameMoment() = runBlocking<Unit> {
        val id = offers.saveDraft(rich(), lines); val seq = next()
        val r = (1..8).map { async(Dispatchers.IO) { runCatching { offers.finalize(id) } } }.awaitAll(); assertEquals(1, r.count { it.isSuccess }); assertEquals(seq + 1, next())
        val i = app.invoiceRepository; val inv = GuideSeed.draft(app, customer, qty = 2.0); val number = i.previewNextNumber(); val a = (1..8).map { async(Dispatchers.IO) { i.finalize(inv).invoiceNumber } }.awaitAll(); assertEquals(listOf(number), a.distinct())
        // A late form of the deleted draft and of the finished one use no number.
        val gone = GuideSeed.draft(app, customer, qty = 1.0); val w = i.getInvoiceWithLineItems(gone)!!; i.deleteDraft(w.invoice); val after = i.previewNextNumber()
        repeat(3) { assertTrue(runCatching { i.saveDraft(w.invoice, w.lineItems) }.isFailure) }; assertTrue(runCatching { i.finalize(gone) }.isFailure); assertEquals(after, i.previewNextNumber()); assertEquals(after, i.finalize(GuideSeed.draft(app, customer, qty = 1.0)).invoiceNumber)
    }
    /** Copy, recurring, from an offer, from an order, from a project: all are stored, with their lines, exactly once. */
    @Test fun draftsKontorMakes() = runBlocking<Unit> {
        val i = app.invoiceRepository; val d = app.database;
        suspend fun ids() = d.invoiceDao().getAll().map { it.id }
        var had = ids()
        suspend fun one(what: String, n: Int) { val now = ids(); assertEquals(what, 1, now.size - had.size); assertEquals("$what: lines", n, i.getInvoiceWithLineItems((now - had.toSet()).single())!!.lineItems.size); had = now }
        val offer = offers.saveDraft(rich(), lines); offers.finalize(offer); offers.convertToInvoice(offer); one("offer", 3); offers.convertToInvoice(offer); assertEquals(had, ids())
        val second = offers.duplicateAsDraft(offer); offers.finalize(second); val order = offers.convertToOrder(second); app.orderRepository.markStages(order, bestaetigtAt = day); one("order", 3)
        val src = GuideSeed.draft(app, customer, qty = 2.0); i.finalize(src); had = ids(); val plan = de.chc.rechnung.domain.RecurringInvoices
        plan.createFromInvoice(app, src, "TEST Miete", RecurringInterval.MONTHLY, LocalDate.of(2027, 3, 1), RecurringInvoice.ALL_MONTHS, LocalDate.of(2027, 3, 31)); had = ids(); val made = plan.createDue(app, LocalDate.of(2027, 4, 2)); println("ZZ recurring made $made"); assertEquals(1, made.size); one("recurring", i.getInvoiceWithLineItems(src)!!.lineItems.size); assertEquals(0, plan.createDue(app, LocalDate.of(2027, 4, 2)).size)
    }
}

@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class OfferFinishedBreakTabletTest : OfferFinishedBreakTest()
