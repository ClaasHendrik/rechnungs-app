package de.chc.rechnung.belege

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/**
 * The interface the rest of the app uses for receipts and bank statements in exports and checks (tax-advisor ZIP,
 * DATEV file, export check, practice-data cleanup). Owned by this module, like OrderRepository for orders.
 *
 * Separate-app preparation (M #11.2, 18.12.2026): callers outside `belege/` see only the types declared here – never
 * [Expense], [ExpenseCategory], [PaidWith] or [BankStatement] – so `belege/` could later move into its own app and
 * deliver the same data through a file or content provider without the export code changing.
 */
object BelegeExportSource {

    /** An expense account category (DATEV settings, Liesmich). [key] is the stable id stored in DatevSettings. */
    data class AccountCategory(val key: String, val label: String, val skr03: String, val skr04: String)

    val accountCategories: List<AccountCategory> get() = ExpenseCategory.entries.map(::categoryOf)

    fun category(key: String): AccountCategory = categoryOf(ExpenseCategory.parse(key))

    private fun categoryOf(c: ExpenseCategory) = AccountCategory(c.name, c.label, c.skr03, c.skr04)

    /** Which money account an expense was paid from (card payments count as bank). */
    enum class Contra { CASH, BANK, PRIVATE }

    /** One bookable part of a receipt: the receipt itself, or one line of a split receipt (37). */
    data class Booking(
        val receiptId: Long, val date: LocalDate, val gross: Double, val taxRate: TaxRateType, val inputTaxDeductible: Boolean,
        val category: AccountCategory, val contra: Contra, val receiptNumber: String, val supplier: String,
    )

    /** A file for the export ZIP: either [text] (CSV, the caller adds the BOM) or the bytes of [file]. */
    class ZipPart(val name: String, val text: String? = null, val file: File? = null)

    fun bookingsOf(expenses: List<Expense>, lines: Map<Long, List<ExpenseLine>> = emptyMap()): List<Booking> =
        expenses.flatMap { Belege.parts(it, lines[it.id].orEmpty()) }.map { e ->
            Booking(
                receiptId = e.id, date = e.date, gross = e.gross, taxRate = e.taxRate, inputTaxDeductible = e.inputTaxDeductible,
                category = categoryOf(e.categoryEnum),
                contra = when (e.paidWithEnum) { PaidWith.CASH -> Contra.CASH; PaidWith.BANK, PaidWith.CARD -> Contra.BANK; PaidWith.PRIVATE -> Contra.PRIVATE },
                receiptNumber = e.receiptNumber, supplier = e.supplier,
            )
        }

    /** Receipts and statements of one period, prepared for export and check. */
    class Bundle internal constructor(
        private val expenses: List<Expense>, private val statements: List<BankStatement>,
        private val lines: Map<Long, List<ExpenseLine>>, private val corrections: List<ExpenseCorrection>,
        private val fileFor: (String) -> File,
    ) {
        val receiptCount: Int get() = expenses.size
        val receiptsWithoutFile: Int get() = expenses.count { it.fileName == null }
        val statementCount: Int get() = statements.size
        val isEmpty: Boolean get() = expenses.isEmpty() && statements.isEmpty()
        /** Ids to mark as exported once the ZIP was written ([markExported]). */
        val receiptIds: List<Long> get() = expenses.map { it.id }
        /** What is booked (DATEV): a split receipt appears once per line. */
        val bookings: List<Booking> get() = bookingsOf(expenses, lines)

        /** Months of [from]..[to] without a bank statement, as labels like "02/2026". */
        fun missingStatementMonths(from: LocalDate, to: LocalDate): List<String> =
            if (to.isBefore(from)) emptyList() else Belege.monthsWithoutStatement(statements, from, to).map(Belege::monthLabel)

        /** Belege.csv, Belege_Korrekturen.csv, receipt files, statement files – only what exists. */
        fun zipParts(): List<ZipPart> = buildList {
            if (expenses.isNotEmpty()) add(ZipPart("Belege.csv", text = Belege.expensesCsv(expenses, lines)))
            if (corrections.isNotEmpty()) add(ZipPart("Belege_Korrekturen.csv", text = Belege.correctionsCsv(expenses, corrections)))
            for (e in expenses) { val f = e.fileName?.let(fileFor) ?: continue; if (f.exists()) add(ZipPart(Belege.exportName(e), file = f)) }
            for (st in statements) { val f = fileFor(st.fileName); if (f.exists()) add(ZipPart(Belege.exportName(st), file = f)) }
        }
    }

    suspend fun forPeriod(app: RechnungApp, from: LocalDate, to: LocalDate): Bundle = withContext(Dispatchers.IO) {
        val db = app.database
        val expenses = db.expenseDao().getBetween(from, to)
        val ids = expenses.map { it.id }.toSet()
        val lines = if (expenses.isEmpty()) emptyMap() else db.expenseLineDao().forExpenses(ids.toList()).groupBy { it.expenseId }
        val corrections = if (expenses.isEmpty()) emptyList() else db.expenseDao().allCorrections().filter { it.expenseId in ids }
        Bundle(expenses, Belege.statementsIn(db.bankStatementDao().getAll(), from, to), lines, corrections) { Belege.file(app, it) }
    }

    /** From now on these receipts only change as a recorded correction (level B). */
    suspend fun markExported(app: RechnungApp, ids: List<Long>, at: Long = System.currentTimeMillis()) {
        if (ids.isNotEmpty()) withContext(Dispatchers.IO) { app.database.expenseDao().markExported(ids, at) }
    }

    /** Practice data: deletes receipts whose supplier [isTest] says is a practice entry, with their files. */
    suspend fun deletePracticeReceipts(app: RechnungApp, isTest: (String) -> Boolean = ::isPracticeSupplier): Int = withContext(Dispatchers.IO) {
        val practice = app.database.expenseDao().getAll().filter { isTest(it.supplier) }
        practice.forEach { Belege.deleteExpense(app, it.id, force = true) }
        practice.size
    }

    /** Number of practice receipts (for showing „Übungsbelege löschen“ only when there are some). */
    suspend fun countPracticeReceipts(app: RechnungApp): Int = withContext(Dispatchers.IO) {
        app.database.expenseDao().getAll().count { isPracticeSupplier(it.supplier) }
    }

    /** Same rule as Kontor's practice customers: the name starts with „TEST“. */
    fun isPracticeSupplier(name: String) = name.trim().startsWith("TEST")
}
