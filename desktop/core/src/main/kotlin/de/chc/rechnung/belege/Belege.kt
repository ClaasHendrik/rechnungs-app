package de.chc.rechnung.belege

import de.chc.rechnung.data.TaxRateType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/*
 * DESKTOP PORT (D-W2) of the pure helpers in app/src/main/java/de/chc/rechnung/belege/Belege.kt
 * ("pure helpers (unit-tested)" section). The original file also stores files through Android
 * (Bitmap, Uri, Context) and cannot be compiled here. Keep this in step with the original;
 * the export parity test compares the resulting CSV with the tablet's.
 */
object Belege {
    private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP)
    private fun num(v: BigDecimal) = money(v).toPlainString().replace('.', ',')

    fun split(e: Expense): Pair<BigDecimal, BigDecimal> {
        val gross = money(BigDecimal.valueOf(e.gross))
        val rate = BigDecimal.valueOf(e.taxRate.rate)
        if (!e.inputTaxDeductible || rate.signum() == 0) return gross to BigDecimal.ZERO.setScale(2)
        val net = gross.divide(BigDecimal.ONE + rate, 2, RoundingMode.HALF_UP)
        return net to (gross - net)
    }

    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9ÄÖÜäöüß _-]"), "").trim().replace(' ', '_').take(40)

    fun exportName(e: Expense): String =
        "Belege/${e.date}_${safe(e.supplier).ifBlank { "Beleg" }}_${e.id}." + (e.fileName?.substringAfterLast('.', "jpg") ?: "jpg")

    fun exportName(s: BankStatement): String =
        "Kontoauszuege/%04d-%02d_%s_%d.%s".format(s.year, s.month, safe(s.accountLabel).ifBlank { "Konto" }, s.id, s.fileName.substringAfterLast('.', "pdf"))

    private fun text(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun expensesCsv(list: List<Expense>): String = buildString {
        append("Datum;Lieferant;Belegnummer;Kategorie;Steuersatz;Brutto;Netto;Vorsteuer;Bezahlt mit;Notiz;Datei\r\n")
        for (e in list) {
            val (net, tax) = split(e)
            append(listOf(
                e.date.format(dFmt), text(e.supplier), text(e.receiptNumber), text(e.categoryEnum.label),
                "${(e.taxRate.rate * 100).toInt()} %" + if (!e.inputTaxDeductible) " (kein Vorsteuerabzug)" else "",
                num(BigDecimal.valueOf(e.gross)), num(net), num(tax), text(e.paidWithEnum.label), text(e.note),
                if (e.fileName != null) text(exportName(e)) else "kein Foto",
            ).joinToString(";")).append("\r\n")
        }
    }

    fun monthsWithoutStatement(statements: List<BankStatement>, from: LocalDate, to: LocalDate): List<YearMonth> {
        val have = statements.map { YearMonth.of(it.year, it.month) }.toSet()
        val out = mutableListOf<YearMonth>()
        var m = YearMonth.from(from)
        while (!m.isAfter(YearMonth.from(to))) { if (m !in have) out += m; m = m.plusMonths(1) }
        return out
    }

    fun statementsIn(statements: List<BankStatement>, from: LocalDate, to: LocalDate) =
        statements.filter { val ym = YearMonth.of(it.year, it.month); !ym.isBefore(YearMonth.from(from)) && !ym.isAfter(YearMonth.from(to)) }

    fun monthLabel(m: YearMonth) = "%02d/%d".format(m.monthValue, m.year)

    val RATES = listOf(TaxRateType.STANDARD, TaxRateType.REDUCED, TaxRateType.ZERO)
}

/** DESKTOP PORT of `BelegeExportSource.Bundle`: the receipts and statements of one period plus a file lookup. */
object BelegeExportSource {
    class Bundle(val expenses: List<Expense>, val statements: List<BankStatement>, val allStatements: List<BankStatement>, val fileFor: (String) -> ByteArray?)

    fun forPeriod(expenses: List<Expense>, statements: List<BankStatement>, from: LocalDate, to: LocalDate, fileFor: (String) -> ByteArray?): Bundle =
        Bundle(
            expenses.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sortedWith(compareBy({ it.date }, { it.id })),
            Belege.statementsIn(statements, from, to), statements, fileFor,
        )
}
