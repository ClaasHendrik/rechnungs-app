package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.InvoiceStatus
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Turnover against the Kleinunternehmer limits of § 19 UStG (as of 2025): the previous
 * calendar year must not have exceeded 25,000 €, and the current year must not exceed
 * 100,000 € — above that the rule ends immediately. So this year's turnover decides two
 * things: above 25,000 € the rule no longer applies next year; above 100,000 € it ends now.
 *
 * Net amounts (for a Kleinunternehmer the same as the invoice total). Counts only invoices in this app: every issued invoice by its invoice date, including
 * imported pre-app invoices; a cancelled invoice and its Stornorechnung (negative) offset
 * each other. Drafts don't count. A rough guide, not a tax assessment — what counts as
 * "Gesamtumsatz" in a given case is for the tax adviser.
 */
object KleinunternehmerLimit {
    val NEXT_YEAR_LIMIT: BigDecimal = BigDecimal("25000")
    val CURRENT_YEAR_LIMIT: BigDecimal = BigDecimal("100000")
    /** From this share of a limit, the Rechnungen list shows a warning too. */
    const val WARN_SHARE = 0.8

    data class Status(val year: Int, val thisYear: BigDecimal, val lastYear: BigDecimal) {
        /** This year's turnover already makes next year ineligible. */
        val nextYearAtRisk get() = thisYear > NEXT_YEAR_LIMIT
        val currentYearExceeded get() = thisYear > CURRENT_YEAR_LIMIT
        val lastYearExceeded get() = lastYear > NEXT_YEAR_LIMIT
        val shareOfNextYearLimit get() = thisYear.toDouble() / NEXT_YEAR_LIMIT.toDouble()
        val warn get() = shareOfNextYearLimit >= WARN_SHARE || lastYearExceeded
    }

    /**
     * Crude projection to 31 December (0.7.2): this year's turnover so far, spread evenly over the
     * days gone by and extended to the whole year. Seasonal businesses (firewood!) will be off -
     * it is a rough second data point, shown only on request. Null in the first 14 days of a year.
     */
    fun projection(status: Status, today: LocalDate = LocalDate.now()): BigDecimal? {
        val day = today.dayOfYear
        if (day < 14) return null
        return status.thisYear.multiply(BigDecimal(today.lengthOfYear())).divide(BigDecimal(day), 0, java.math.RoundingMode.HALF_UP)
    }

    /** 745 (Umstieg auf Kontor): settings key for the turnover a business made in [year] before it used Kontor. */
    fun beforeKontorKey(year: Int) = "umsatz_vor_kontor_$year"

    /** Reads the stored turnover-before-Kontor for this and last year (if entered) and computes the status. */
    suspend fun compute(app: de.chc.rechnung.RechnungApp, today: LocalDate = LocalDate.now()): Status {
        val before = buildMap {
            for (y in listOf(today.year, today.year - 1)) {
                val raw = app.settingsRepository.uiChoice(beforeKontorKey(y), "").first()
                parseAmount(raw)?.let { put(y, it) }
            }
        }
        return compute(app.database, today, before)
    }

    /** "12.345,67" / "12345.67" / "12345" → amount; blank or unreadable → null. */
    fun parseAmount(raw: String): BigDecimal? {
        val t = raw.trim().replace(" ", "").replace("€", "")
        if (t.isEmpty()) return null
        val normalised = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
        return normalised.toBigDecimalOrNull()?.takeIf { it.signum() >= 0 }
    }

    /**
     * [beforeKontor]: turnover per year entered in the Umstieg assistant. For a year that has it, that sum
     * replaces the imported old invoices of the same year (otherwise they would count twice); invoices
     * written in Kontor always count.
     */
    suspend fun compute(db: AppDatabase, today: LocalDate = LocalDate.now(), beforeKontor: Map<Int, BigDecimal> = emptyMap()): Status {
        val itemsByInvoice = db.invoiceLineItemDao().getAll().groupBy { it.invoiceId }
        var thisYear = beforeKontor[today.year] ?: BigDecimal.ZERO
        var lastYear = beforeKontor[today.year - 1] ?: BigDecimal.ZERO
        for (inv in db.invoiceDao().getAll()) {
            if (inv.status == InvoiceStatus.DRAFT) continue
            val year = inv.invoiceDate.year
            if (year != today.year && year != today.year - 1) continue
            if (inv.isImported && beforeKontor.containsKey(year)) continue
            val amount = TaxCalculator.totalsFor(inv, itemsByInvoice[inv.id].orEmpty()).netSubtotal
            if (year == today.year) thisYear += amount else lastYear += amount
        }
        return Status(today.year, thisYear, lastYear)
    }
}
