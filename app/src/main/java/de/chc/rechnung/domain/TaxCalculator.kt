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
    val grossTotal: BigDecimal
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
        val net = money(BigDecimal.valueOf(item.quantity) * BigDecimal.valueOf(item.unitPriceNet))
        val rate = effectiveRate(item.taxRateType, kleinunternehmer)
        val tax = money(net * rate)
        return LineCalculation(netTotal = net, taxAmount = tax, grossTotal = money(net + tax))
    }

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

    /** True if any line item uses the reverse-charge rate, in which case the §13b UStG note must be printed. */
    fun requiresReverseChargeNote(items: List<InvoiceLineItem>, kleinunternehmer: Boolean): Boolean =
        !kleinunternehmer && items.any { it.taxRateType == TaxRateType.REVERSE_CHARGE }
}
