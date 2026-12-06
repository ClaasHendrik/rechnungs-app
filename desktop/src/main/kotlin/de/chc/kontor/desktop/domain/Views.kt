package de.chc.kontor.desktop.domain

import de.chc.rechnung.belege.Belege
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.TaxAdvisorExport
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

// ================================================================================================ A2 · Zahlungen
/** Everything about money coming in (Level A, own area "Zahlungen"). Payments of drafts never exist; Storno chains are excluded from "open". */
class PaymentsView(private val logic: StandLogic) {
    private val d = logic.stand.data
    private val today = logic.today

    data class Received(val payment: Payment, val invoice: Invoice, val customerName: String)

    val received: List<Received> by lazy {
        d.payments.mapNotNull { p -> d.invoiceById[p.invoiceId]?.takeIf { it.status != InvoiceStatus.DRAFT }?.let { Received(p, it, d.customerName(it.customerId)) } }
            .sortedWith(compareByDescending<Received> { it.payment.date }.thenByDescending { it.payment.id })
    }

    /** Invoices with money still due (incl. overdue), oldest due date first. */
    val open: List<InvoiceListView.Row> by lazy {
        logic.invoiceRows.filter { InvoiceListView.matches(it, InvoiceListView.View.OPEN) || InvoiceListView.matches(it, InvoiceListView.View.OVERDUE) }
            .sortedBy { logic.paymentStatus(it.invoice)?.dueDate ?: it.invoice.invoiceDate }
    }
    val overdue: List<InvoiceListView.Row> by lazy { open.filter { it.overdue } }

    val openTotal: BigDecimal get() = open.fold(BigDecimal.ZERO) { a, r -> a + r.due }
    val overdueTotal: BigDecimal get() = overdue.fold(BigDecimal.ZERO) { a, r -> a + r.due }
    fun receivedIn(from: LocalDate, to: LocalDate): BigDecimal =
        received.filter { !it.payment.date.isBefore(from) && !it.payment.date.isAfter(to) }.fold(BigDecimal.ZERO) { a, r -> a + BigDecimal.valueOf(r.payment.amount) }
    val receivedThisMonth get() = YearMonth.from(today).let { receivedIn(it.atDay(1), it.atEndOfMonth()) }
    val receivedThisYear get() = receivedIn(LocalDate.of(today.year, 1, 1), LocalDate.of(today.year, 12, 31))
    fun daysOverdue(r: InvoiceListView.Row): Long = logic.paymentStatus(r.invoice)?.dueDate?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) } ?: 0
}

// ================================================================================================ A4 · Preistabellen
/**
 * Read-only view of a tablet price table (PriceMatrixGroup): rows = axis 0, columns = axis 1, one block per axis-2
 * option. A cell is the product carrying exactly that option per axis (same matching rule as the tablet's
 * `PriceMatrix.keyOf`); products outside every table are "Weitere Artikel".
 */
class PriceTableView(group: PriceMatrixGroup, categories: List<AttributeCategory>, options: List<AttributeOption>, products: List<Product>) {
    val name = group.name
    data class Axis(val category: AttributeCategory, val options: List<AttributeOption>)

    val axes: List<Axis> = listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId).mapNotNull { id ->
        categories.firstOrNull { it.id == id }?.let { c -> Axis(c, options.filter { it.categoryId == c.id }.sortedWith(compareBy({ it.sortOrder }, { it.label.lowercase() }))) }
    }
    val complete = axes.size == listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId).size

    private fun keyOf(p: Product): List<Long>? {
        val values = AttributeJson.decode(p.attributeValuesJson)
        return axes.map { a -> (values[a.category.id] as? AttributeValue.SelectOption)?.optionId ?: return null }
    }
    private val byKey: Map<List<Long>, Product> = if (!complete) emptyMap() else products.mapNotNull { p -> keyOf(p)?.let { it to p } }.toMap()
    val productIds: Set<Long> = byKey.values.map { it.id }.toSet()

    val rows get() = axes.getOrNull(0)?.options.orEmpty()
    val columns get() = axes.getOrNull(1)?.options
    val blocks get() = axes.getOrNull(2)?.options

    fun cell(row: AttributeOption, column: AttributeOption?, block: AttributeOption?): Product? =
        byKey[listOfNotNull(row.id, column?.id, block?.id)]

    companion object {
        fun all(logic: StandLogic): List<PriceTableView> = logic.stand.data.let { d ->
            d.priceGroups.sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() })).map { PriceTableView(it, d.categories, d.options, d.products) }
        }
    }
}

// ================================================================================================ A6 · Excel lists
/**
 * CSV lists for Excel (Level A, A6): always the whole list (Claas, 06.12.), same format as the tax-advisor export –
 * semicolon, CRLF, UTF-8 with BOM, German numbers and dates. Invoices and payments reuse the export's own CSV code;
 * receipts reuse the tablet's Belege CSV. Drafts are not in the invoice list (no number, not issued).
 */
object CsvLists {
    private const val BOM = "﻿"
    private fun text(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
    private fun row(vararg cells: String) = cells.joinToString(";") + "\r\n"

    fun customers(logic: StandLogic): String = BOM + buildString {
        val d = logic.stand.data
        append(row("Kundennummer", "Name", "Straße", "Hausnummer", "PLZ", "Ort", "Land", "Telefon", "E-Mail", "Art", "USt-IdNr.",
            "Leitweg-ID", "Entwurf", "Rechnungen", "Umsatz brutto", "Offen", "Notiz"))
        val rowsBy = logic.invoiceRows.groupBy { it.invoice.customerId }
        for (c in d.customers.sortedWith(compareBy({ it.customerNumber?.toLongOrNull() ?: Long.MAX_VALUE }, { it.name.lowercase() }))) {
            val rs = rowsBy[c.id].orEmpty().filter { it.invoice.status != InvoiceStatus.DRAFT }
            val active = rs.filter { it.invoice.status != InvoiceStatus.CANCELLED && !it.invoice.isStornoInvoice }
            append(row(text(c.customerNumber.orEmpty()), text(c.name), text(c.street), text(c.houseNumber), text(c.postalCode), text(c.city), text(c.country),
                text(c.phone), text(c.email), text(c.taxStatus.label), text(c.vatId), text(c.buyerReference), if (c.isDraft) "ja" else "nein",
                rs.size.toString(), num(active.fold(BigDecimal.ZERO) { a, r -> a + r.gross }), num(rs.fold(BigDecimal.ZERO) { a, r -> a + r.due }), text(c.notes)))
        }
    }

    fun invoices(logic: StandLogic): String = BOM + TaxAdvisorExport.invoicesCsv(
        logic.exportSource.all.filter { it.invoice.status != InvoiceStatus.DRAFT }
            .sortedWith(compareBy({ it.invoice.invoiceDate }, { it.invoice.invoiceYear ?: 0 }, { it.invoice.invoiceSeq ?: 0 })),
        logic.today,
    )

    fun payments(logic: StandLogic): String = BOM + TaxAdvisorExport.paymentsCsv(
        logic.exportSource.all, TaxAdvisorExport.Period(LocalDate.of(1900, 1, 1), LocalDate.of(9999, 12, 31), "alle"),
    )

    fun receipts(logic: StandLogic): String = BOM + Belege.expensesCsv(logic.stand.data.expenses.sortedBy { it.date })

    private fun num(v: BigDecimal) = v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',')

    fun fileName(list: String, today: LocalDate) = "Kontor_${list}_${today}.csv"
}
