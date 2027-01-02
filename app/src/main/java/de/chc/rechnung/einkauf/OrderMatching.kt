package de.chc.rechnung.einkauf

import de.chc.verbund.KontorEinkaufContract as C
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * C4.3 (Claas 20.12.2026): which open purchase order an arriving supplier invoice belongs to.
 *
 * Kontor only **suggests**; the user confirms in Einkauf & Lager („Übernehmen“, then „Speichern“). Nothing is
 * assigned or booked here. Differences in quantity or price are listed calmly, as information.
 *
 * Rule:
 * - candidates are the supplier's orders that are still open (BESTELLT, TEILWEISE_GELIEFERT);
 * - an invoice line belongs to an order line when it contains the order line's supplier article number
 *   (strong), else when both texts are the same after normalising case and spaces (weak);
 * - the order with the most matched lines wins (strong counts double, ties → the newer order);
 * - no line matches at all: suggest only if the supplier has exactly one open order.
 */
object OrderMatching {

    data class Suggestion(val orderId: Long, val orderNumber: String, val reason: String, val notes: List<String>)

    private val OPEN = setOf("BESTELLT", "TEILWEISE_GELIEFERT")

    fun suggest(lines: List<C.InvoiceLine>, supplierOrders: List<C.Order>): Suggestion? {
        val open = supplierOrders.filter { it.status in OPEN }
        if (open.isEmpty()) return null
        val scored = open.map { o -> o to matches(lines, o) }
        val best = scored.filter { it.second.isNotEmpty() }
            .maxWithOrNull(compareBy<Pair<C.Order, List<Match>>> { (_, m) -> m.sumOf { if (it.strong) 2L else 1L } }
                .thenBy { it.first.orderDate }.thenBy { it.first.id })
        if (best != null) {
            val (order, m) = best
            val reason = if (m.any { it.strong }) "Artikelnummern des Lieferanten stimmen überein (${m.size} von ${de.chc.rechnung.ui.components.counted(order.lines.size, "Position", "Positionen")})."
            else "Gleiche Positionen wie in der Bestellung (${m.size} von ${order.lines.size})."
            return Suggestion(order.id, order.number, reason, notes(m))
        }
        if (open.size == 1) {
            val o = open.single()
            return Suggestion(o.id, o.number, "Einzige offene Bestellung bei diesem Lieferanten.", emptyList())
        }
        return null
    }

    data class Match(val invoice: C.InvoiceLine, val order: C.OrderLine, val strong: Boolean)

    /** Each order line and each invoice line is used at most once; strong matches first. */
    fun matches(lines: List<C.InvoiceLine>, order: C.Order): List<Match> {
        val out = mutableListOf<Match>()
        val usedInv = mutableSetOf<Int>()
        val usedOrd = mutableSetOf<Long>()
        for (ol in order.lines) {
            val no = ol.supplierItemNumber.trim()
            if (no.length < 2) continue
            val il = lines.firstOrNull { it.index !in usedInv && containsToken(it.description, no) } ?: continue
            out += Match(il, ol, strong = true); usedInv += il.index; usedOrd += ol.id
        }
        for (ol in order.lines) {
            if (ol.id in usedOrd) continue
            val key = norm(ol.description)
            if (key.isEmpty()) continue
            val il = lines.firstOrNull { it.index !in usedInv && norm(it.description) == key } ?: continue
            out += Match(il, ol, strong = false); usedInv += il.index; usedOrd += ol.id
        }
        return out
    }

    /** Calm notes: only where the invoice differs from the order. */
    fun notes(matches: List<Match>): List<String> = matches.flatMap { m ->
        val name = m.order.description.ifBlank { m.invoice.description }
        val invQty = dec(m.invoice.quantity)
        val ordQty = dec(m.order.quantity)
        val out = mutableListOf<String>()
        if (invQty != null && ordQty != null && invQty.compareTo(ordQty) != 0) {
            out += "$name: berechnet ${num(invQty)} ${m.order.unit}".trimEnd() + ", bestellt ${num(ordQty)} ${m.order.unit}".trimEnd() + "."
        }
        val net = dec(m.invoice.netAmount)
        val ordPrice = dec(m.order.unitPriceNet)
        if (net != null && invQty != null && invQty.signum() != 0 && ordPrice != null) {
            val invPrice = net.divide(invQty, 2, RoundingMode.HALF_UP)
            if (invPrice.subtract(ordPrice.setScale(2, RoundingMode.HALF_UP)).abs() >= BigDecimal("0.01")) {
                out += "$name: Preis ${euro(invPrice)} je ${m.order.unit.ifBlank { "Stück" }}, bestellt zu ${euro(ordPrice)}."
            }
        }
        out
    }

    private fun containsToken(text: String, no: String): Boolean {
        val t = text.lowercase(Locale.GERMANY); val n = no.lowercase(Locale.GERMANY)
        var i = t.indexOf(n)
        while (i >= 0) {
            val before = if (i == 0) ' ' else t[i - 1]
            val after = if (i + n.length >= t.length) ' ' else t[i + n.length]
            if (!before.isLetterOrDigit() && !after.isLetterOrDigit()) return true
            i = t.indexOf(n, i + 1)
        }
        return false
    }

    private fun norm(s: String) = s.lowercase(Locale.GERMANY).replace(Regex("\\s+"), " ").trim()
    private fun dec(s: String) = s.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toBigDecimalOrNull()
    private fun num(d: BigDecimal) = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 3 }.format(d)
    private fun euro(d: BigDecimal) = NumberFormat.getCurrencyInstance(Locale.GERMANY).format(d)
}
