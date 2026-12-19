package de.chc.einkauf

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** Amounts travel as decimal strings („62.50“); the screens show and take German numbers („62,50“). */
object Money {
    private val de = Locale.GERMANY
    fun parse(s: String?): BigDecimal? = s?.trim()?.takeIf { it.isNotEmpty() }?.replace(" ", "")?.let {
        // Accept „1.234,50“, „1234,5“ and „1234.50“ – lenient on purpose.
        val n = if (it.contains(',')) it.replace(".", "").replace(',', '.') else it
        n.toBigDecimalOrNull()
    }
    fun wire(b: BigDecimal?): String? = b?.setScale(2, RoundingMode.HALF_UP)?.toPlainString()
    fun wireQty(b: BigDecimal?): String? = b?.stripTrailingZeros()?.toPlainString()
    /** „1.234,50 €“ with a non-breaking space, so the sign never wraps onto its own line (same on every device). */
    fun euro(s: String?): String = parse(s)?.let {
        NumberFormat.getNumberInstance(de).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(it) + "\u00A0€"
    } ?: "–"
    /** Input field text for a wire amount: „62,50“. */
    fun field(s: String?): String = parse(s)?.let { NumberFormat.getNumberInstance(de).apply { minimumFractionDigits = 2; maximumFractionDigits = 2; isGroupingUsed = false }.format(it) } ?: ""
    fun qtyField(s: String?): String = parse(s)?.stripTrailingZeros()?.toPlainString()?.replace('.', ',') ?: ""

    /** Margin hint: sales net minus purchase net, and percent of the sales price (null when it can't be said). */
    fun margin(salesNet: String?, purchaseNet: String?): Pair<BigDecimal, Int>? {
        val s = parse(salesNet) ?: return null
        val p = parse(purchaseNet) ?: return null
        if (s.signum() <= 0) return null
        val m = s - p
        return m to m.multiply(BigDecimal(100)).divide(s, 0, RoundingMode.HALF_UP).toInt()
    }
}
