package de.chc.rechnung.verbund

import android.content.Context
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.belege.KontorLookContract
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Semaphore
import de.chc.rechnung.belege.BelegeHandoverContract as BelegeHandover
import de.chc.rechnung.zeiten.ZeitenHandoverContract as ZeitenHandover
import de.chc.verbund.KontorBelegeContract as Belege
import de.chc.verbund.KontorEinkaufContract as Einkauf
import de.chc.verbund.KontorKontakteContract as Kontakte
import de.chc.verbund.KontorLagerContract as Lager
import de.chc.verbund.KontorTermineContract as Termine
import de.chc.verbund.KontorZeitenContract as Zeiten

/**
 * Kontor's restore mark (see [de.chc.verbund.KontorMark]): a random value, written anew when a backup is restored. It lies
 * in noBackupFilesDir and is in no backup, so restoring the same backup twice changes it twice.
 *
 * Writes of the extra apps and a restore take turns: a write is either wholly before the restore (and part of its safety
 * copy) or comes after it, and then the new mark refuses it.
 */
object RestoreMark {
    private const val FILE = "verbund-restore-mark"
    /** A write holds one permit, a restore all of them. Fair, so writes queue behind a waiting restore. */
    private val gate = Semaphore(ALL, true)
    private const val ALL = Int.MAX_VALUE

    private fun file(context: Context) = File(context.noBackupFilesDir, FILE)

    @Synchronized fun current(context: Context): String =
        file(context).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() } ?: renew(context)

    @Synchronized fun renew(context: Context): String = UUID.randomUUID().toString().also { mark ->
        val target = file(context)
        val part = File(target.parentFile, "$FILE.part")
        part.writeText(mark)
        check(part.renameTo(target)) { "restore mark" }
    }

    /** One write of an extra app. */
    fun <T> writing(block: () -> T): T {
        gate.acquireUninterruptibly()
        try { return block() } finally { gate.release() }
    }

    /** A restore: waits for the writes under way, and holds the others back until it is over. */
    suspend fun <T> restoring(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        gate.acquireUninterruptibly(ALL)
        try { block() } finally { gate.release(ALL) }
    }

    private val READS = setOf(
        Verbund.METHOD_CONTRACT, Verbund.METHOD_ENTITLEMENTS, Verbund.METHOD_TAX_STATUS,
        KontorLookContract.METHOD, KontorBankContract.METHOD_OPEN_INVOICES,
        BelegeHandover.METHOD_INFO, ZeitenHandover.METHOD_INFO, Belege.FILE,
        Zeiten.CUSTOMERS, Zeiten.PRODUCTS_HOURLY, Zeiten.OFFERS, Zeiten.ORDERS, Zeiten.INVOICES,
        Einkauf.SUPPLIERS, Einkauf.CUSTOMERS_ONLY, Einkauf.ARTICLES, Einkauf.ORDERS, Einkauf.RECEIVED_INVOICES,
        Einkauf.NEXT_ORDER_NUMBER, Einkauf.ORDER_PDF,
        Lager.STOCK, Lager.MOVEMENTS, Lager.REORDER_SUGGESTION,
        Termine.LIST, Termine.GET, Termine.CUSTOMERS, Termine.LINKS, Termine.WORKERS,
        Kontakte.MATCH,
    )
    private val ZEITEN_READS = setOf(
        Zeiten.PROJECTS_ALL, Zeiten.PROJECT_BY_ID, Zeiten.PROJECT_FOR_OFFER, Zeiten.PROJECT_FOR_ORDER, Zeiten.PROJECTS_FOR_CUSTOMER,
        Zeiten.PROJECTS_COUNT_FOR_CUSTOMER, Zeiten.ENTRIES_ALL, Zeiten.ENTRIES_FOR_PROJECT, Zeiten.ENTRY_BY_ID,
        Zeiten.ENTRIES_FOR_INVOICE, Zeiten.RECENT_WORKERS,
    )
    private val BELEGE_READS = setOf(
        Belege.EXPENSES_ALL, Belege.EXPENSES_BETWEEN, Belege.EXPENSE_BY_ID, Belege.CORRECTIONS, Belege.CORRECTIONS_ALL,
        Belege.STATEMENTS_ALL, Belege.STATEMENT_BY_ID, Belege.LINES_FOR, Belege.LINES_FOR_MANY, Belege.BANK_ALL, Belege.BANK_OPEN,
        Belege.BANK_OPEN_INCOMING, Belege.BANK_BY_ID, Belege.BANK_ADDED, Belege.MAPPING_GET,
    )

    /** True for a call that changes nothing. Everything not listed counts as a write, so a new method is protected. */
    fun isRead(method: String, arg: String?): Boolean = when (method) {
        Zeiten.DAO -> op(arg) in ZEITEN_READS
        Belege.DAO -> op(arg) in BELEGE_READS
        else -> method in READS
    }

    private fun op(arg: String?): String = runCatching { JSONObject(arg ?: "{}").optString("op") }.getOrDefault("")
}
