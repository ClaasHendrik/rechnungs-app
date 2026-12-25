package de.chc.rechnung.domain

import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import java.math.BigDecimal
import java.math.RoundingMode

data class LineCalculation(
    val netTotal: BigDecimal,
    val taxAmount: BigDecimal,
    val grossTotal: BigDecimal
)

data class InvoiceTotals(
    /** Sum of every line's net amount, before the whole-invoice discount. */
    val netSubtotalBeforeDiscount: BigDecimal,
    /** The discount percentage this was calculated with (0 if none). */
    val discountPercent: Int,
    /** How much the discount removed from [netSubtotalBeforeDiscount] (0.00 if [discountPercent] is 0). */
    val discountAmount: BigDecimal,
    /** Net subtotal *after* the discount — what tax is actually calculated on. */
    val netSubtotal: BigDecimal,
    /** Tax amount grouped by the rate that produced it, e.g. 19% -> 45.60 EUR, calculated on the discounted amount. Empty entries (0.00) are still listed for transparency. */
    val taxByRate: Map<TaxRateType, BigDecimal>,
    val taxTotal: BigDecimal,
    val grossTotal: BigDecimal,
    /** Net after discount per rate, filled only in „Endpreise“ mode where it is derived from gross (the e-invoice must use exactly these). */
    val netByRate: Map<TaxRateType, BigDecimal> = emptyMap()
)

/**
 * All money math for an invoice. Centralised here so the Kleinunternehmer
 * (§19 UStG) rule, reverse-charge handling, the whole-invoice discount and
 * net/gross conversion are applied exactly once and consistently, whether
 * the number is shown in the UI, printed on paper, or exported as a PDF.
 *
 * Kleinunternehmer rule: when [kleinunternehmer] is true, no VAT is added
 * regardless of a line's nominal [InvoiceLineItem.taxRateType] — the net
 * amount simply *is* the amount owed, and the invoice must carry the §19
 * note (see [de.chc.rechnung.data.BusinessSettings.kleinunternehmerNote]).
 * The nominal tax rate on each line is still stored, so nothing is lost if
 * the setting is ever turned off for future invoices.
 *
 * Discount: a single whole-invoice percentage (0/5/10/…/50), applied to
 * every line's net amount *before* tax is calculated on it. Since a flat
 * percentage discount commutes with adding tax — net·(1-d)·(1+rate) equals
 * (net·(1+rate))·(1-d) — the result is identical whether you think of the
 * discount as being taken off the net price or off the final customer
 * price, which is exactly the "regardless of with/without tax" behaviour
 * asked for. It's applied per tax-rate bucket (not per individual line) so
 * an invoice mixing several tax rates still ends up with the right total.
 */
object TaxCalculator {

    private fun money(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    private fun effectiveRate(rate: TaxRateType, kleinunternehmer: Boolean): BigDecimal =
        if (kleinunternehmer) BigDecimal.ZERO else BigDecimal.valueOf(rate.rate)

    fun calculateLine(item: InvoiceLineItem, kleinunternehmer: Boolean): LineCalculation {
        if (item.grossPricing && !kleinunternehmer) return grossLine(item)
        val net = money(BigDecimal.valueOf(item.quantity) * BigDecimal.valueOf(item.unitPriceNet))
        val rate = effectiveRate(item.taxRateType, kleinunternehmer)
        val tax = money(net * rate)
        return LineCalculation(netTotal = net, taxAmount = tax, grossTotal = money(net + tax))
    }

    /**
     * 734 (D6) „Endpreise (brutto)“: the customer price is fixed to the cent – unit gross = unit net × (1 + rate)
     * rounded to cents, line gross = quantity × unit gross, and the VAT is taken out of it. 45,00 € stays 45,00 €
     * (net-first rounding printed 45,01 €).
     */
    private fun grossLine(item: InvoiceLineItem): LineCalculation {
        val factor = BigDecimal.ONE + BigDecimal.valueOf(item.taxRateType.rate)
        val unitGross = money(BigDecimal.valueOf(item.unitPriceNet) * factor)
        val gross = money(BigDecimal.valueOf(item.quantity) * unitGross)
        val net = money(gross.divide(factor, 10, RoundingMode.HALF_UP))
        return LineCalculation(netTotal = net, taxAmount = gross - net, grossTotal = gross)
    }

    /** Unit price incl. VAT as printed in „Endpreise“ mode. */
    fun unitGross(item: InvoiceLineItem): BigDecimal =
        money(BigDecimal.valueOf(item.unitPriceNet) * (BigDecimal.ONE + BigDecimal.valueOf(item.taxRateType.rate)))

    /**
     * Given a price that already includes tax (e.g. the amount you actually
     * want the customer to pay), returns the net amount that produces it —
     * the inverse of adding [rate]'s tax to a net amount. Used when a price
     * is entered "gross" rather than net.
     */
    fun netFromGross(gross: BigDecimal, rate: TaxRateType, kleinunternehmer: Boolean): BigDecimal {
        val divisor = BigDecimal.ONE + effectiveRate(rate, kleinunternehmer)
        return money(gross.divide(divisor, 10, RoundingMode.HALF_UP))
    }

    /**
     * Unit price behind a gross unit price, kept to 4 decimals (0.7.1): with only 2 decimals,
     * 3 × "10,00 € brutto" came out as 29,99 €. Totals are still rounded to cents per line.
     */
    fun unitNetFromGross(gross: BigDecimal, rate: TaxRateType, kleinunternehmer: Boolean): BigDecimal {
        val divisor = BigDecimal.ONE + effectiveRate(rate, kleinunternehmer)
        return gross.divide(divisor, 4, RoundingMode.HALF_UP)
    }

    /** The inverse of [netFromGross]: what a net amount becomes once [rate]'s tax is added. */
    fun grossFromNet(net: BigDecimal, rate: TaxRateType, kleinunternehmer: Boolean): BigDecimal =
        money(net * (BigDecimal.ONE + effectiveRate(rate, kleinunternehmer)))

    /**
     * A draft has no tax state of its own yet: every place that shows a draft's amount passes it through here, so it
     * follows today's setting like the editor and the PDF. Issued, cancelled and imported invoices stay as stored.
     * null = the setting is not loaded yet.
     */
    fun asShown(invoice: de.chc.rechnung.data.Invoice, smallBusinessToday: Boolean?): de.chc.rechnung.data.Invoice =
        if (smallBusinessToday != null && invoice.status == de.chc.rechnung.data.InvoiceStatus.DRAFT && !invoice.isImported)
            invoice.copy(kleinunternehmerAtIssue = smallBusinessToday) else invoice

    /**
     * Totals for a stored invoice. An imported older invoice ([Invoice.isImported])
     * has no line items, only the gross amount printed on the original, so its
     * totals are that amount with no tax breakdown (net/tax unknown).
     */
    fun totalsFor(invoice: de.chc.rechnung.data.Invoice, items: List<InvoiceLineItem>): InvoiceTotals {
        if (invoice.isImported) {
            val gross = money(BigDecimal.valueOf(invoice.importedGrossTotal ?: 0.0))
            return InvoiceTotals(
                netSubtotalBeforeDiscount = gross, discountPercent = 0, discountAmount = BigDecimal.ZERO.setScale(2),
                netSubtotal = gross, taxByRate = emptyMap(), taxTotal = BigDecimal.ZERO.setScale(2), grossTotal = gross
            )
        }
        return calculateInvoiceTotals(items, invoice.kleinunternehmerAtIssue, invoice.discountPercent)
    }

    fun calculateInvoiceTotals(items: List<InvoiceLineItem>, kleinunternehmer: Boolean, discountPercent: Int = 0): InvoiceTotals {
        if (!kleinunternehmer && items.any { it.grossPricing }) return grossTotals(items, discountPercent)
        val rawNetByRate = linkedMapOf<TaxRateType, BigDecimal>()
        for (item in items) {
            val calc = calculateLine(item, kleinunternehmer)
            val key = item.taxRateType
            rawNetByRate[key] = (rawNetByRate[key] ?: BigDecimal.ZERO) + calc.netTotal
        }
        val netSubtotalBeforeDiscount = money(rawNetByRate.values.fold(BigDecimal.ZERO) { acc, v -> acc + v })

        val discountFactor = BigDecimal.ONE - BigDecimal.valueOf(discountPercent.toLong(), 2)
        val taxByRate = linkedMapOf<TaxRateType, BigDecimal>()
        var netSubtotal = BigDecimal.ZERO
        for ((rate, rawNet) in rawNetByRate) {
            val discountedNet = money(rawNet * discountFactor)
            netSubtotal += discountedNet
            taxByRate[rate] = money(discountedNet * effectiveRate(rate, kleinunternehmer))
        }
        netSubtotal = money(netSubtotal)

        val taxTotal = money(taxByRate.values.fold(BigDecimal.ZERO) { acc, v -> acc + v })
        return InvoiceTotals(
            netSubtotalBeforeDiscount = netSubtotalBeforeDiscount,
            discountPercent = discountPercent,
            discountAmount = money(netSubtotalBeforeDiscount - netSubtotal),
            netSubtotal = netSubtotal,
            taxByRate = taxByRate,
            taxTotal = taxTotal,
            grossTotal = money(netSubtotal + taxTotal)
        )
    }

    /**
     * 734 (D6): totals in „Endpreise“ mode. Per rate: the gross sum is what the customer pays; the net is the sum of the
     * line nets (so the e-invoice's line amounts add up exactly) and the VAT is the difference. A discount is taken
     * off the gross sum; its net then follows from the gross.
     */
    private fun grossTotals(items: List<InvoiceLineItem>, discountPercent: Int): InvoiceTotals {
        val grossBy = linkedMapOf<TaxRateType, BigDecimal>()
        val netBy = linkedMapOf<TaxRateType, BigDecimal>()
        for (item in items) {
            val c = calculateLine(item, false)
            grossBy[item.taxRateType] = (grossBy[item.taxRateType] ?: BigDecimal.ZERO) + c.grossTotal
            netBy[item.taxRateType] = (netBy[item.taxRateType] ?: BigDecimal.ZERO) + c.netTotal
        }
        val netBefore = money(netBy.values.fold(BigDecimal.ZERO) { a, v -> a + v })
        val factor = BigDecimal.ONE - BigDecimal.valueOf(discountPercent.toLong(), 2)
        val taxBy = linkedMapOf<TaxRateType, BigDecimal>()
        val dNetBy = linkedMapOf<TaxRateType, BigDecimal>()
        var net = BigDecimal.ZERO
        var gross = BigDecimal.ZERO
        for ((rate, g) in grossBy) {
            val dGross = if (discountPercent == 0) money(g) else money(g * factor)
            val dNet = if (discountPercent == 0) money(netBy.getValue(rate))
                else money(dGross.divide(BigDecimal.ONE + BigDecimal.valueOf(rate.rate), 10, RoundingMode.HALF_UP))
            taxBy[rate] = dGross - dNet
            dNetBy[rate] = dNet
            net += dNet; gross += dGross
        }
        val taxTotal = money(taxBy.values.fold(BigDecimal.ZERO) { a, v -> a + v })
        return InvoiceTotals(
            netSubtotalBeforeDiscount = netBefore, discountPercent = discountPercent,
            discountAmount = money(netBefore - net), netSubtotal = money(net), taxByRate = taxBy,
            taxTotal = taxTotal, grossTotal = money(gross), netByRate = dNetBy
        )
    }

    /**
     * Net per rate after the discount, adding up exactly to [InvoiceTotals.netSubtotal] of [totals]: for every list that names the
     * rates one by one (tax adviser, DATEV). With „Endpreise“ and a discount the net follows from the price with tax, so
     * taking the discount off the net sum again would be a cent off.
     */
    fun netByRate(items: List<InvoiceLineItem>, totals: InvoiceTotals, kleinunternehmer: Boolean): Map<TaxRateType, BigDecimal> {
        val factor = BigDecimal.ONE - BigDecimal.valueOf(totals.discountPercent.toLong(), 2)
        return items.groupBy { it.taxRateType }.mapValues { (rate, lines) ->
            totals.netByRate[rate] ?: money(lines.fold(BigDecimal.ZERO) { a, li -> a + calculateLine(li, kleinunternehmer).netTotal } * factor)
        }
    }

    /** True if any line item uses the reverse-charge rate, in which case the §13b UStG note must be printed. */
    fun requiresReverseChargeNote(items: List<InvoiceLineItem>, kleinunternehmer: Boolean): Boolean =
        !kleinunternehmer && items.any { it.taxRateType == TaxRateType.REVERSE_CHARGE }
}
