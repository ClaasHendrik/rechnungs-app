package de.chc.zeiten

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.Verbund
import java.math.BigDecimal
import de.chc.verbund.KontorZeitenContract as C

/**
 * The Zeiten app's end of the App-Verbund (design §2): signature-protected (manifest). `contract`, and what Kontor
 * reads live once Zeiten has moved here (Z #38 point 2): projects (per customer, with totals) and the open hours.
 */
class ZeitenVerbundProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val app = context?.applicationContext as? RechnungApp ?: return null
        return when (method) {
            Verbund.METHOD_CONTRACT -> Bundle().apply {
                putInt(Verbund.KEY_CONTRACT, Verbund.CONTRACT_VERSION)
                putLong(Verbund.KEY_APP_VERSION, appVersion())
            }
            C.ZEITEN_PROJECTS -> C.bundle(C.projectsJson(kotlinx.coroutines.runBlocking { projects(app, arg?.toLongOrNull()) }))
            C.ZEITEN_OPEN_MINUTES -> C.bundle(C.openMinutesJson(kotlinx.coroutines.runBlocking { openMinutes(app) }))
            else -> null
        }
    }

    // M #41: these answers only matter while Kontor still holds a read-only copy of an earlier take-over, i.e. until
    // „Daten an Kontor zurückgeben“ – so they read the app's old own database, never Kontor (no loop).
    private suspend fun projects(app: RechnungApp, customerId: Long?): List<C.ProjectInfo> {
        val db = app.localDatabase
        val list = if (customerId != null) db.projectDao().forCustomer(customerId) else db.projectDao().getAll()
        return list.map { p ->
            val t = Zeiten.totals(db.timeEntryDao().forProject(p.id))
            C.ProjectInfo(p.id, p.name, p.customerId, p.offerId, p.orderId, p.isClosed,
                t.minutes, t.billableOpenMinutes, BigDecimal.valueOf(t.billableOpenNet).toPlainString(), t.billedMinutes, t.internalMinutes,
                p.closedAt?.toString(), p.createdAt)
        }
    }

    /** This app's Zeiten part for Kontor's mirror (backup, Kontor's read-only screens), carrying the take-over it belongs to. */
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor? {
        val ctx = context ?: return null
        if (uri.path?.trimStart('/') != de.chc.rechnung.zeiten.ZeitenHandoverContract.PATH_PART || mode != "r") return null
        val file = java.io.File(java.io.File(ctx.cacheDir, "verbund").apply { mkdirs() }, "zeiten-part.zip")
        val db = (ctx.applicationContext as RechnungApp).localDatabase.openHelper.readableDatabase
        file.outputStream().use { de.chc.rechnung.zeiten.ZeitenTransfer.write(db, it, ZeitenHandover.tookOverAt(ctx)) }
        return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** Billable hours not yet invoiced (without the order-cover rule: only shown during the short time until the hand-back). */
    private suspend fun openMinutes(app: RechnungApp): Int =
        app.localDatabase.timeEntryDao().getAll().filter { it.billable && it.invoiceId == null }.sumOf { it.minutes }

    private fun appVersion(): Long = runCatching {
        val ctx = context!!
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
