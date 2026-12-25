package de.chc.rechnung.belege

import android.net.Uri
import androidx.compose.runtime.Composable
import de.chc.rechnung.RechnungApp
import de.chc.verbund.StrictReads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The entry points the app shell (MainActivity, navigation, start page, Offene Posten, module switch, drafts,
 * support copy) uses for „Belege & Ausgaben“. Separate-app preparation (M #11.2, 18.12.2026): outside `belege/`
 * only this object and [BelegeExportSource] are used; screens and data classes behind them stay internal to the module.
 * Showing them only while the module is switched on is the caller's job (Modules.belege) – see
 * docs/planung/belege-eigene-app.md for the list.
 */
object BelegeEntry {
    /**
     * Read-only mode (Claas 18.12.: Belege without Kontor = existing data read-only + „Kontor installieren“, no new
     * entries). When an app provides a notice here, the Belege screens show it at the top of the overview and offer no
     * way to add, change, delete or import. Kontor never sets it; the separate Belege app does while Kontor is missing.
     */
    val LocalReadOnlyNotice = androidx.compose.runtime.staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

    /**
     * Extra item at the end of the receipts list. The separate Belege app shows „Übungsbelege löschen“ there (M #36);
     * Kontor has its own button in Einstellungen and sets nothing.
     */
    val LocalOverviewFooter = androidx.compose.runtime.staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

    /** Route-level screens. */
    @Composable fun Overview(onBack: () -> Unit, onOpenExpense: (Long) -> Unit, onOpenStatement: (Long) -> Unit, statementsTab: Boolean = false) =
        de.chc.rechnung.belege.ui.BelegeScreen(onBack, onOpenExpense, onOpenStatement, initialTab = if (statementsTab) 1 else 0)

    @Composable fun ExpenseEditor(id: Long, onDone: () -> Unit) = de.chc.rechnung.belege.ui.ExpenseEditorScreen(id, onDone)

    @Composable fun StatementEditor(id: Long, onDone: () -> Unit) = de.chc.rechnung.belege.ui.StatementEditorScreen(id, onDone)

    /** A bank statement file (CAMT or CSV) handed over by „Teilen“ or the file picker. */
    @Composable fun StatementImport(uri: Uri, onClose: () -> Unit) = de.chc.rechnung.belege.bank.BankStatementImport(uri, onClose)

    /** Card on Offene Posten: imported incoming payments waiting for a decision (shows nothing when there are none). */
    @Composable fun BankPaymentsCard() = de.chc.rechnung.belege.bank.BankPaymentsCard()

    /**
     * 770: is [lineId] already booked? True = booked to [invoiceId] (a repeat, nothing to do), false = still free.
     * Refuses an unknown line and one that was booked to another invoice.
     */
    suspend fun bankLineBooked(dao: BankLineDao, lineId: Long, invoiceId: Long): Boolean {
        val line = dao.getById(lineId) ?: error("Diese Zahlung gibt es in Kontor nicht mehr.")
        if (line.statusEnum != BankLineStatus.BOOKED) return false
        if (line.invoiceId != invoiceId) error("Diese Zahlung ist schon auf eine andere Rechnung gebucht.")
        return true
    }

    /** 770: marks [lineId] as booked to [invoiceId]; run it in the same transaction as the payment. */
    suspend fun markBankLineBooked(dao: BankLineDao, lineId: Long, invoiceId: Long) =
        dao.setStatus(lineId, BankLineStatus.BOOKED.name, invoiceId)

    /** A receipt handed over by the Scanner: its confirmed values wait for the form that opens exactly this [file]. */
    fun rememberScanned(file: ByteArray, h: de.chc.verbund.ScannerHandover) = ScannedReceipt.remember(file, h)

    /** True for a CAMT.053 bank statement (for guessing what a shared file is). */
    fun isCamt(bytes: ByteArray): Boolean = de.chc.rechnung.belege.bank.BankImport.isCamt(bytes)

    /** Any receipt or bank statement stored (module switch "auto": on if data exists). */
    suspend fun hasData(app: RechnungApp): Boolean = withContext(Dispatchers.IO) {
        app.database.expenseDao().getAll().isNotEmpty() || app.database.bankStatementDao().getAll().isNotEmpty()
    }

    /** Unfinished-input check: the receipt behind a draft still exists. Without an answer from Kontor: yes, so typed input is never thrown away for that. */
    suspend fun receiptExists(app: RechnungApp, id: Long): Boolean = withContext(Dispatchers.IO + StrictReads) {
        try { app.database.expenseDao().getById(id) != null }
        catch (c: kotlinx.coroutines.CancellationException) { throw c }
        catch (_: Exception) { true }
    }

    /** Is receipt [id] still the one that was [loaded]? Its number alone does not say so once Kontor was restored. No answer = no. */
    suspend fun sameReceipt(app: RechnungApp, id: Long, loaded: Any?): Boolean = withContext(Dispatchers.IO + StrictReads) {
        try { app.database.expenseDao().getById(id)?.let { it.createdAt == (loaded as? Expense)?.createdAt } == true }
        catch (c: kotlinx.coroutines.CancellationException) { throw c }
        catch (_: Exception) { false }
    }
}

/**
 * Belege's part of backup and support copy. The full backup today copies the whole shared database and filesDir,
 * so Belege is in it automatically; this object names what belongs to the module, so a later Belege app knows what
 * to carry over and the support copy anonymises it in one place.
 */
object BelegeBackupPart {
    /** Database tables owned by Belege (schema 37). */
    val TABLES = listOf("expenses", "expense_corrections", "expense_lines", "bank_statements", "bank_lines", "bank_csv_mappings")

    /** Folder inside filesDir with receipt and statement files. */
    const val FILES_DIR = Belege.DIR

    /** Support copy: supplier names, notes, texts, files and bank details out. Each step tolerates an older schema. */
    fun anonymiseForSupport(db: android.database.sqlite.SQLiteDatabase) {
        runCatching { db.execSQL("UPDATE expenses SET supplier = 'Lieferant ' || id, receiptNumber = '', note = '', fileName = NULL") }
        runCatching { db.execSQL("UPDATE bank_statements SET accountLabel = 'Konto', fileName = 'entfernt'") }
        runCatching { db.execSQL("UPDATE expenses SET changedBy = CASE WHEN changedBy = '' THEN '' ELSE 'Gerät' END") }
        runCatching { db.execSQL("UPDATE expense_corrections SET oldValue = '', newValue = '', reason = '', device = 'Gerät'") }
        // 37: imported bank lines carry names, IBANs and payment references.
        runCatching { db.execSQL("UPDATE bank_lines SET counterparty = 'Gegenkonto', iban = '', reference = '', dedupeKey = 'x' || id") }
    }
}
