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
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 773: the invoice form saves only what the user has changed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class InvoiceSavesOnlyChangesTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val line = InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "RM", unitPriceNet = 90.0, taxRateType = TaxRateType.REDUCED)
    private val day = LocalDate.of(2026, 12, 1)
    private fun new(change: (Invoice) -> Invoice = { it }, l: List<InvoiceLineItem> = listOf(line)) = runBlocking {
        GuideSeed.base(app)
        val customer = app.database.customerDao().upsert(Customer(name = "TEST Kunde", street = "TEST Weg", houseNumber = "1", postalCode = "10115", city = "Berlin",
            customerNumber = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database)))
        app.invoiceRepository.saveDraft(change(Invoice(customerId = customer, templateId = app.database.invoiceTemplateDao().getDefault()!!.id, invoiceDate = day, performanceDate = day,
            firstDueDate = day.plusDays(14), notes = "TEST alt")), l)
    }
    private fun now(id: Long) = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!!.let { InvoiceRecord(it.invoice, it.lineItems.sortedBy { l -> l.position }) } }
    private fun save(from: InvoiceRecord, i: Invoice, l: List<InvoiceLineItem>, a: Map<String, ClashAnswer> = emptyMap()) = runBlocking {
        val v = InvoiceParts.all(true).valuesOf(from)
        try { app.invoiceRepository.saveDraft(i, l, null, FormEdit(FormStart(v, v), a, true)); emptyList() } catch (e: NeedsAnswer) { e.clashes }
    }
    private fun elsewhere(id: Long, change: (InvoiceRecord) -> InvoiceRecord) = runBlocking { change(now(id)).let { app.invoiceRepository.saveDraft(it.invoice, it.lines) } }
    private fun String.plain() = replace('\u00a0', ' ')

    @Test fun whatWasChangedElsewhereStays() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(invoice = it.invoice.copy(firstDueDate = day.plusDays(30), discountPercent = 10), lines = listOf(line.copy(quantity = 5.0))) }
        assertTrue(save(opened, opened.invoice.copy(notes = "TEST neu"), opened.lines).isEmpty())
        now(id).let { assertEquals(listOf("TEST neu", day.plusDays(30), 10, 5.0), listOf(it.invoice.notes, it.invoice.firstDueDate, it.invoice.discountPercent, it.lines.single().quantity)) }
    }
    /** The discount changes the total, so it is asked together with the positions, and each choice shows its own total. */
    @Test fun bothChangedShowsLinesDiscountAndTotal() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(invoice = it.invoice.copy(discountPercent = 10)) }
        val mine = listOf(line.copy(quantity = 3.0))
        val c = save(opened, opened.invoice, mine).single()
        assertEquals("2 RM TEST Buche zu 90,00 €\nRabatt: 10 %\nGesamt: 162,00 €", c.stored.plain()); assertEquals("3 RM TEST Buche zu 90,00 €\nGesamt: 270,00 €", c.entered.plain())
        assertEquals("nothing written", 2.0, now(id).lines.single().quantity, 0.0)
        assertTrue(save(opened, opened.invoice, mine, mapOf(c.key to ClashAnswer(c.storedValue, true))).isEmpty())
        now(id).let { assertEquals(0 to 3.0, it.invoice.discountPercent to it.lines.single().quantity) }
    }
    @Test fun merkmaleAreShownInTheQuestion() = runBlocking {
        val db = app.database
        val id = new(); val cat = db.attributeCategoryDao().upsert(AttributeCategory(name = "TEST Trocknung", sortOrder = 99))
        val (a, b) = listOf("TEST ofenfertig", "TEST frisch").map { db.attributeOptionDao().upsert(AttributeOption(categoryId = cat, label = it, sortOrder = 0)) }
        fun with(o: Long) = listOf(line.copy(attributeValuesJson = AttributeJson.encode(mapOf(cat to AttributeValue.SelectOption(o)))))
        val opened = now(id); elsewhere(id) { it.copy(lines = with(a)) }
        val c = save(opened, opened.invoice, with(b)).single()
        assertTrue(c.stored, "TEST Buche (TEST ofenfertig)" in c.stored); assertTrue(c.entered, "TEST Buche (TEST frisch)" in c.entered)
    }
    @Test fun paymentIsOneQuestion() {
        val id = new(); val opened = now(id)
        elsewhere(id) { it.copy(invoice = it.invoice.copy(installmentCount = 3)) }
        val c = save(opened, opened.invoice.copy(paymentTerms = PaymentTerms.IMMEDIATE, firstDueDate = day), opened.lines).single()
        assertEquals("Rechnungsdatum 01.12.2026\nÜberweisung, 3 Raten, monatlich, erste am 15.12.2026", c.stored); assertEquals("Rechnungsdatum 01.12.2026\nÜberweisung, Sofort ohne Abzug", c.entered)
    }
    /** No date of supply stored: the form shows the invoice date, and that is what the finished invoice must carry. */
    @Test fun supplyDateTheUserSawIsStored() {
        val id = new({ it.copy(performanceDate = null) }); val opened = now(id)
        assertTrue(save(opened, opened.invoice.copy(performanceDate = day), opened.lines).isEmpty())
        assertEquals(day, now(id).invoice.performanceDate)
    }
    /** Second check: only the invoice date is changed; the day of supply the user read must not move with it. */
    @Test fun supplyDateStaysWhenTheInvoiceDateMoves() {
        val id = new({ it.copy(performanceDate = null) }); val opened = now(id)
        assertTrue(save(opened, opened.invoice.copy(invoiceDate = day.plusDays(4), firstDueDate = day.plusDays(18), performanceDate = day), opened.lines).isEmpty())
        now(id).invoice.let { assertEquals(day.plusDays(4) to day, it.invoiceDate to it.performanceDate) }
    }
    /** A recurring draft with a fixed due day: due in 30 days, the plan says 14. „{Tage}“ and a copy use the real distance. */
    @Test fun daysFitTheDueDate() = runBlocking {
        val id = new({ it.copy(firstDueDate = day.plusDays(30), fixedDueDate = true, paymentTermsDays = 14, introText = "TEST zahlbar in {Tage} Tagen") })
        assertEquals("the draft shows it, too", 30, de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, id)!!.second.paymentTermsDays)
        val i = app.invoiceRepository.finalize(id, day.plusDays(2))
        assertEquals(listOf(day.plusDays(30), 28), listOf(i.firstDueDate, i.paymentTermsDays))
        val copy = now(app.invoiceRepository.duplicateAsDraft(id, day.plusDays(10))!!).invoice
        assertEquals(listOf(day.plusDays(38), 28), listOf(copy.firstDueDate, copy.paymentTermsDays))
        val usual = app.invoiceRepository.finalize(new(), day.plusDays(2)); assertEquals(listOf(day.plusDays(16), 14), listOf(usual.firstDueDate, usual.paymentTermsDays))
    }
    /** Columns no form writes have their own ways; every other one is in a part. */
    @Test fun everyColumnIsInAPart() {
        fun sample(c: Class<*>, n: Int): Any = when {
            c == Long::class.javaPrimitiveType || c == java.lang.Long::class.java -> n.toLong()
            c == Int::class.javaPrimitiveType || c == Integer::class.java -> n
            c == Boolean::class.javaPrimitiveType || c == java.lang.Boolean::class.java -> n == 2
            c == java.lang.Double::class.java || c == Double::class.javaPrimitiveType -> n.toDouble()
            c == String::class.java -> "$n"; c == LocalDate::class.java -> day.plusDays(n.toLong())
            c.isEnum -> c.enumConstants!![n - 1]!!
            else -> error("unknown type $c")
        }
        val fields = Invoice::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        fun filled(n: Int) = Invoice(customerId = 1, templateId = 1).also { i -> fields.forEach { it.set(i, sample(it.type, n)) } }
        val b = filled(2)
        var r = InvoiceRecord(filled(1), emptyList()); InvoiceParts.all(true).forEach { r = it.take(r, InvoiceRecord(b, listOf(line))) }
        assertEquals(OWN_WAYS, fields.filter { it.get(r.invoice) != it.get(b) }.map { it.name }.toSet())
        assertEquals(listOf(line), r.lines)
    }

    private var open by mutableStateOf(true)
    private var preview by mutableStateOf<Long?>(null)
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().isNotEmpty()
    private fun wait(t: String, part: Boolean = false) = compose.waitUntil(30_000) { there(t, part) }
    private fun note(t: String) { compose.onNode(hasSetTextAction() and hasText("Notizen (intern", true)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun show(id: Long) { compose.setContent { RechnungTheme { if (open) InvoiceEditorScreen(id, onDone = { open = false }, onPreview = { preview = it }) } }; wait("TEST alt", true) }
    private fun tapSave() = compose.onNode(hasText("Änderungen speichern (noch keine Nummer)")).performScrollTo().performClick()
    private fun finish() {
        compose.onNode(hasText("Rechnung abschließen (Nummer vergeben)")).performScrollTo().performClick(); wait("Rechnung abschließen?")
        compose.onNode(hasText("Abschließen")).performClick(); compose.waitForIdle()
    }

    private fun issued() = compose.waitUntil(30_000) { compose.waitForIdle(); preview != null }

    @Test fun formAsksAndStoresTheAnswer() {
        val id = new(); show(id); note("TEST von hier")
        elsewhere(id) { it.copy(invoice = it.invoice.copy(notes = "TEST von dort"), lines = listOf(line.copy(quantity = 7.0))) }
        tapSave(); wait("Inzwischen geändert")
        assertEquals("TEST von dort", now(id).invoice.notes)
        compose.onNode(hasText("Ihre Eingabe: TEST von hier", true)).performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        compose.waitUntil(30_000) { now(id).invoice.notes == "TEST von hier" }
        assertEquals(7.0, now(id).lines.single().quantity, 0.0)
    }
    /** Positions changed elsewhere, then „abschließen“: no number before the user has seen them. */
    @Test fun nothingFinalWithUnseenContent() {
        val id = new(); show(id)
        elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 7.0))) }
        finish(); compose.waitUntil(30_000) { compose.onAllNodes(hasSetTextAction() and hasText("7")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("no number yet", null, now(id).invoice.invoiceNumber)
        finish(); issued()
        now(id).let { assertTrue(it.invoice.invoiceNumber != null); assertEquals(7.0, it.lines.single().quantity, 0.0) }
    }
    /** Saved first, then finished: the message after the save says that something came from elsewhere. */
    @Test fun saveSaysWhatCameFromElsewhere() {
        val id = new(); show(id); elsewhere(id) { it.copy(lines = listOf(line.copy(quantity = 7.0))) }
        compose.onNode(hasText("Notizen (intern", true) and hasSetTextAction()).performScrollTo()
        val changes = FormChanges.savedText("Änderungen gespeichert", true)
        tapSave(); compose.waitUntil(30_000) { compose.waitForIdle(); org.robolectric.shadows.ShadowToast.getTextOfLatestToast() == changes }
        assertEquals("Änderungen gespeichert", FormChanges.savedText("Änderungen gespeichert", false))
    }
    /** A price with more decimals than the form shows, and nobody changed anything: it finishes at the first tap, with the price the user read. */
    @Test fun priceIsStoredAsShown() {
        val id = new(l = listOf(line.copy(unitPriceNet = 90.123456))); show(id)
        finish(); issued()
        assertEquals(90.1235, now(id).lines.single().unitPriceNet, 0.0)
    }

    private companion object {
        val OWN_WAYS = setOf("id", "invoiceNumber", "status", "kleinunternehmerAtIssue", "isImported", "importedGrossTotal", "attachmentPath", "invoiceYear", "invoiceSeq",
            "numberSeries", "customerNumber", "cancelsInvoiceId", "customerSnapshotJson", "issuerSnapshotJson", "attributeSnapshotJson", "internalNote", "internalNoteRev",
            "internalNoteChangedAt", "internalNoteChangedBy", "issuedPdfSha256", "issuedXmlSha256", "issuedEInvoice", "recurringId", "partialNo")
    }
}
