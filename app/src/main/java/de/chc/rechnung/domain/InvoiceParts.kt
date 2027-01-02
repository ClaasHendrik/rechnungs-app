package de.chc.rechnung.domain

import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.ui.components.FormPart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class InvoiceRecord(val invoice: Invoice, val lines: List<InvoiceLineItem>)

/**
 * 773: a draft invoice in parts, so that its form saves only what the user has changed. Number, status, snapshots, the recurring plan
 * and the internal note have their own ways; the tax setting of a draft always follows today's.
 */
internal object InvoiceParts {
    const val LINES = "lines"

    private fun day(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    private fun part(key: String, label: String, show: (Invoice) -> String, value: (Invoice) -> String = show, group: String? = null, take: (Invoice, Invoice) -> Invoice) =
        FormPart<InvoiceRecord>(key, label, { value(it.invoice) }, { show(it.invoice) }, group) { a, b -> a.copy(invoice = take(a.invoice, b.invoice)) }

    /** The form shows the invoice date as long as no date of supply is stored. */
    private fun supply(i: Invoice): Pair<LocalDate, LocalDate?> = (i.performanceDate ?: i.invoiceDate).let { from -> from to i.performanceEndDate?.takeIf { it.isAfter(from) } }

    private fun payment(i: Invoice): String = "Rechnungsdatum ${day(i.invoiceDate)}\n" + i.paymentType.label + ", " + when {
        i.paymentTerms != PaymentTerms.DAYS -> i.paymentTerms.label
        i.installmentCount > 1 -> "${i.installmentCount} Raten, ${i.installmentInterval.label}, erste am ${day(i.firstDue())}"
        else -> "fällig am ${day(i.firstDue())}"
    }

    private fun lines(r: InvoiceRecord, kleinunternehmer: Boolean, details: (InvoiceLineItem) -> String): String =
        (if (r.invoice.invoiceKind == InvoiceKind.NORMAL) "" else listOf(r.invoice.invoiceKind.label, r.invoice.advanceLabel).filter(String::isNotBlank).joinToString(": ") + "\n") +
            LineTexts.show(r.lines, kleinunternehmer, r.invoice.discountPercent, details)

    /**
     * Positions, discount and the kind of invoice are one part: only together they make the total the user reads, and deductions without
     * their Schlussrechnung have no meaning. So are the dates and terms that make the due date.
     */
    fun all(
        kleinunternehmer: Boolean, customerNames: Map<Long, String> = emptyMap(), templateNames: Map<Long, String> = emptyMap(),
        details: (InvoiceLineItem) -> String = { "" }
    ): List<FormPart<InvoiceRecord>> = listOf(
        part("customer", "Kunde", { customerNames[it.customerId].orEmpty() }, { "${it.customerId}" }, "where") { a, b -> a.copy(customerId = b.customerId) },
        part("template", "Vordruck / Layout", { templateNames[it.templateId].orEmpty() }, { "${it.templateId}" }) { a, b -> a.copy(templateId = b.templateId) },
        part("supply", "Leistungsdatum", { i -> supply(i).let { (from, to) -> day(from) + (to?.let { " – ${day(it)}" } ?: "") } }) { a, b ->
            a.copy(performanceDate = b.performanceDate, performanceEndDate = b.performanceEndDate)
        },
        part("payment", "Rechnungsdatum und Zahlung", ::payment, {
            listOf(it.invoiceDate, it.paymentType, it.paymentTerms, it.firstDue(), it.fixedDueDate, it.installmentCount, if (it.installmentCount > 1) it.installmentInterval else null).toString()
        }) { a, b ->
            a.copy(invoiceDate = b.invoiceDate, paymentType = b.paymentType, paymentTerms = b.paymentTerms, paymentTermsDays = b.paymentTermsDays, firstDueDate = b.firstDueDate,
                fixedDueDate = b.fixedDueDate, installmentCount = b.installmentCount, installmentInterval = b.installmentInterval)
        },
        part("delivery", "Lieferadresse", { it.run { deliveryText(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity) } },
            { it.run { listOf(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, deliveryPostalConfirmed).toString() } }, "where") { a, b ->
            a.copy(deliveryAddressEnabled = b.deliveryAddressEnabled, deliveryName = b.deliveryName, deliveryStreet = b.deliveryStreet, deliveryHouseNumber = b.deliveryHouseNumber,
                deliveryPostalCode = b.deliveryPostalCode, deliveryCity = b.deliveryCity, deliveryPostalConfirmed = b.deliveryPostalConfirmed)
        },
        part("taxRelevant", "Steuerlich relevant", { if (it.taxRelevant) "Ja" else "Nein" }) { a, b -> a.copy(taxRelevant = b.taxRelevant) },
        FormPart(LINES, "Positionen und Rabatt", { r ->
            r.invoice.run { listOf(invoiceKind, advanceGroupId, advanceLabel, deductionsCombined, discountPercent) }.toString() + LineTexts.value(r.lines)
        }, { lines(it, kleinunternehmer, details) }) { a, b ->
            a.copy(lines = b.lines, invoice = a.invoice.copy(invoiceKind = b.invoice.invoiceKind, advanceGroupId = b.invoice.advanceGroupId, advanceLabel = b.invoice.advanceLabel,
                deductionsCombined = b.invoice.deductionsCombined, discountPercent = b.invoice.discountPercent))
        },
        part("introText", "Einleitungstext", { it.introText ?: "Standard" }, { it.introText?.let { t -> "=$t" } ?: "" }) { a, b -> a.copy(introText = b.introText) },
        part("notes", "Notizen (intern, nicht gedruckt)", { it.notes }) { a, b -> a.copy(notes = b.notes) },
    )
}
