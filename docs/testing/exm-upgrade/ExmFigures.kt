package de.chc.rechnung.exm

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.TaxCalculator
import kotlinx.coroutines.flow.first
import java.io.File
import java.time.LocalDate

/** The same file runs in the old version (writes) and in the new one (compares). TEST data only. */
val TODAY: LocalDate = LocalDate.of(2026, 12, 25)

/** What the version itself computes from its data, as text: every invoice, every line, every payment, every sum. */
suspend fun figures(app: RechnungApp): Map<String, String> {
    val all = TaxAdvisorExport.loadAll(app)
    val out = sortedMapOf<String, String>()
    for (y in 2017..2027) {
        val p = TaxAdvisorExport.Period(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), "$y")
        val (chosen, excluded) = TaxAdvisorExport.select(all, p, TaxAdvisorExport.Options())
        out["$y-invoices"] = TaxAdvisorExport.invoicesCsv(chosen, p.to)
        out["$y-lines"] = TaxAdvisorExport.linesCsv(chosen) { it.description }
        out["$y-payments"] = TaxAdvisorExport.paymentsCsv(all, p)
        out["$y-summary"] = TaxAdvisorExport.summaryCsv(chosen, all, p, app.settings(), excluded)
    }
    out["totals"] = all.sortedBy { it.invoice.id }.joinToString("\n") { b ->
        val t = TaxCalculator.totalsFor(b.invoice, b.items); "${b.invoice.id};${b.invoice.invoiceNumber};${b.invoice.status};$t"
    }
    out["open"] = OpenInvoiceList.load(app, TODAY).joinToString("\n")
    val h = HomeSummary.compute(app, TODAY)
    out["home"] = "next ${h.nextInvoiceNumber}; overdue ${h.overdue.size} ${h.overdueAmount}; open ${h.openInvoices.size} ${h.openAmount}; drafts ${h.drafts.size}; " +
        "orders ${h.ordersToDeliver.size}; offers ${h.offersExpiring.size}; revenue ${h.revenueThisYear}; minutes ${h.openBillableMinutes}"
    return out
}

suspend fun RechnungApp.settings(): de.chc.rechnung.data.BusinessSettings {
    return settingsRepository.settingsFlow.first()
}

private val NOT_DATA = setOf("android_metadata", "room_master_table", "sqlite_sequence")
fun tables(db: SupportSQLiteDatabase): List<String> = db.query("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name").use { c ->
    buildList { while (c.moveToNext()) add(c.getString(0)) } }.filter { it !in NOT_DATA && !it.startsWith("sqlite_") }
fun columns(db: SupportSQLiteDatabase, t: String): List<String> = db.query("PRAGMA table_info(`$t`)").use { c -> buildList { while (c.moveToNext()) add(c.getString(1)) } }
private fun cell(c: Cursor, i: Int) = when (c.getType(i)) {
    Cursor.FIELD_TYPE_NULL -> "∅"
    Cursor.FIELD_TYPE_BLOB -> c.getBlob(i).joinToString("") { "%02x".format(it) }
    Cursor.FIELD_TYPE_FLOAT -> java.lang.Double.doubleToLongBits(c.getDouble(i)).let { "${c.getDouble(i)}#$it" } // bit for bit
    else -> c.getString(i).replace("\\", "\\\\").replace("\n", "\\n").replace("|", "\\p")
}
/** One line per row: `table|column=value|…`, only the [cols] the old version knew. */
fun rows(db: SupportSQLiteDatabase, t: String, cols: List<String>): List<String> =
    db.query("SELECT ${cols.joinToString { "`$it`" }} FROM `$t`").use { c -> buildList { while (c.moveToNext()) add(cols.indices.joinToString("|") { "${cols[it]}=" + cell(c, it) }) } }.sorted()

fun sha(f: File): String = java.security.MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
private val NOT_FILES = setOf("datastore", "backups", "restore_tmp", "profileInstalled", "protokoll", "pc_export")
fun files(root: File): Map<String, String> = root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).invariantSeparatorsPath to it }
    .filterKeys { it.substringBefore('/') !in NOT_FILES }.mapValues { sha(it.value) }.toSortedMap()
