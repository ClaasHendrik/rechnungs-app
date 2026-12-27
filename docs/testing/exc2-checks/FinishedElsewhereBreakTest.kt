package de.chc.rechnung.safety

import androidx.compose.runtime.mutableStateOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.*
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/**
 * An invoice finished elsewhere while its form is still open: which differences count as input ([InvoiceRepository.differsFromIssued])?
 * Every value of an invoice alone, and unchanged invoices of every kind through the form itself. TEST data only.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FinishedElsewhereBreakTest : FinalInvoices() {
    private val finished = "Diese Rechnung wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern."

    /** Every value the form can change, alone, by reflection over the stored classes: which are not seen as a change? */
    @Test fun everyValueAlone() {
        begin(false); val day = LocalDate.now().minusDays(9)
        val id = runBlocking { app.invoiceRepository.saveDraft(Invoice(customerId = customer, templateId = db.invoiceTemplateDao().getDefault()!!.id, invoiceDate = day, performanceDate = day.minusDays(3), performanceEndDate = day.minusDays(1), firstDueDate = day.plusDays(14), installmentCount = 3, installmentInterval = InstallmentInterval.MONTHLY, introText = "TEST", notes = "TEST"),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD), InvoiceLineItem(invoiceId = 0, position = 1, description = "TEST B", quantity = 1.0, unit = "Stück", unitPriceNet = 5.0, taxRateType = TaxRateType.STANDARD))) }
        val (i, l) = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!! }; val lines = l.sortedBy { it.position }; runBlocking { app.invoiceRepository.finalize(id) }
        fun differs(a: Invoice, b: List<InvoiceLineItem> = lines) = runBlocking { app.invoiceRepository.differsFromIssued(id, a, b) }
        assertEquals("nothing changed", false, differs(i))
        fun other(v: Any?, type: Class<*>): Any? = when { v is LocalDate -> v.plusDays(1); v is Int -> v + 1; v is Long -> v + 1; v is Double -> v + 0.5; v is Boolean -> !v; v is String -> v + "x"
            v is Enum<*> -> v.javaClass.enumConstants!!.first { it != v }; type == String::class.java -> "x"; type == LocalDate::class.java -> LocalDate.now().plusDays(1); type == java.lang.Long::class.java -> 5L; type == java.lang.Integer::class.java -> 5; type == java.lang.Double::class.java -> 5.0; else -> error("$type") }
        fun <T : Any> same(x: T, copy: T, check: (T) -> Boolean): List<String> { val out = mutableListOf<String>()
            for (f in x.javaClass.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) && !it.isSynthetic }) { f.isAccessible = true; val v = f.get(copy); f.set(copy, other(v, f.type)); if (!check(copy)) out += f.name; f.set(copy, v) }; return out.sorted() }
        val invoice = same(i, i.copy(notes = i.notes)) { differs(it) }; val line = same(lines[0], lines[0].copy(position = 0)) { differs(i, listOf(it, lines[1])) }
        println("ZZ NOT SEEN, invoice: $invoice"); println("ZZ NOT SEEN, line: $line")
        assertEquals("a line less, more, moved", listOf(true, true, true), listOf(differs(i, lines.take(1)), differs(i, lines + lines[0]), differs(i, lines.reversed())))
        assertEquals("invoice date and due date together", false, differs(i.copy(invoiceDate = day.plusDays(1), firstDueDate = day.plusDays(15), performanceDate = i.performanceDate)))
        println("ZZ supply set to the date of the form, the draft had none: ${supply()}")
    }

    /** The draft had no date of supply, the invoice was finished today; the form now names the draft's own old date. */
    private fun supply(): Boolean = runBlocking {
        val day = LocalDate.now().minusDays(9); val t = db.invoiceTemplateDao().getDefault()!!.id; val l = listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD))
        val i = Invoice(customerId = customer, templateId = t, invoiceDate = day, performanceDate = LocalDate.now(), firstDueDate = day.plusDays(14)); val id = app.invoiceRepository.saveDraft(i, l); app.invoiceRepository.finalize(id)
        app.invoiceRepository.differsFromIssued(id, i.copy(id = id, performanceDate = day), l)
    }

    private val opened = mutableListOf<Long>()
    /** Each invoice opened in the form, finished elsewhere, nothing changed: the finished invoice must open. */
    @Test fun unchangedOfEveryKind() {
        val today = LocalDate.now(); val which = mutableStateOf(0L); begin(false); var said = linkedMapOf<String, String>()
        compose.setContent { RechnungTheme { androidx.compose.runtime.key(which.value) { if (which.value != 0L) InvoiceEditorScreen(which.value, {}, { opened += it }) } } }
        fun item(p: Double = 10.0, r: TaxRateType = TaxRateType.STANDARD) = listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST", quantity = 2.5, unit = "Stück", unitPriceNet = p, taxRateType = r))
        fun draft(l: List<InvoiceLineItem> = item(), day: LocalDate = today, more: (Invoice) -> Invoice = { it }) = runBlocking { app.invoiceRepository.saveDraft(more(Invoice(customerId = customer, templateId = db.invoiceTemplateDao().getDefault()!!.id, invoiceDate = day, performanceDate = day, firstDueDate = day.plusDays(14))), l) }
        fun set(small: Boolean = false, gross: Boolean = false, end: Boolean = false) = runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = small, pricesIncludeVat = gross, endPrices = end)) }
        val old = today.minusDays(1); val s = TaxRateType.STANDARD; val r = TaxRateType.REDUCED
        val kinds = linkedMapOf<String, () -> Long>(
            "plain" to { draft() }, "plain, gross prices" to { set(gross = true); draft(item(8.40336134)) }, "end prices" to { set(end = true, gross = true); draft(item(8.40336134).map { it.copy(grossPricing = true) }) },
            "discount, instalments" to { set(); draft { it.copy(discountPercent = 5, installmentCount = 3) } }, "cash" to { draft { it.copy(paymentTerms = PaymentTerms.CASH_ON_DELIVERY, paymentType = PaymentType.CASH) } }, "at once, instalments left over" to { draft { it.copy(paymentTerms = PaymentTerms.IMMEDIATE, installmentCount = 3) } },
            "first partial" to { draft { it.copy(invoiceKind = InvoiceKind.PARTIAL, advanceLabel = "TEST Dach ") } }, "period" to { draft { it.copy(performanceDate = today.minusDays(20), performanceEndDate = today.minusDays(2)) } }, "fixed due date" to { draft(day = old) { it.copy(fixedDueDate = true, performanceDate = today.minusDays(3)) } },
            "final, instalments" to { finalDraft(listOf(300_001L to s, 70_013L to r), listOf(listOf(33_333L to s), listOf(9_999L to s, 1_111L to r)), 5, 3, InstallmentInterval.MONTHLY, today) },
            "final, of yesterday" to { finalDraft(listOf(300_001L to s), listOf(listOf(33_333L to s)), 0, 3, InstallmentInterval.MONTHLY, old) },
            "small business" to { set(small = true); draft() }, "small business, partial" to { draft { it.copy(invoiceKind = InvoiceKind.PARTIAL, advanceLabel = "TEST Zaun") } },
            "of yesterday" to { set(); draft(day = old) }, "of yesterday, supply three days ago" to { draft(day = old) { it.copy(performanceDate = today.minusDays(3)) } }, "of yesterday, no supply stored" to { draft(day = old) { it.copy(performanceDate = null) } })
        for ((name, make) in kinds) {
            val id = make(); opened.clear(); ShadowToast.reset(); compose.runOnIdle { which.value = id }; waitFor(button("Änderungen speichern (noch keine Nummer)")); settle()
            runBlocking { app.invoiceRepository.finalize(id) }; press("Änderungen speichern (noch keine Nummer)"); settle()
            val window = compose.onAllNodes(androidx.compose.ui.test.hasText(finished, substring = true)).fetchSemanticsNodes().isNotEmpty()
            said[name] = if (window) "WINDOW" else if (opened == listOf(id)) "opens" else "nothing"; if (window) { oneTap(inDialog("OK")); settle() }
        }
        println("ZZ UNCHANGED $said"); assertEquals("each opens the finished invoice", kinds.keys.associateWith { "opens" }, said)
    }
}
