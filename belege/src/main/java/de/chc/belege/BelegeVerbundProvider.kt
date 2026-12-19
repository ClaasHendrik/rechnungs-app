package de.chc.belege

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import de.chc.verbund.Verbund

/**
 * The Belege app's end of the App-Verbund (design §2): signature-protected (manifest). `contract`, the Belege part for
 * Kontor's mirror (openFile, used before Kontor's export and backup) and `belege.markExported`.
 */
class BelegeVerbundProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        return when (method) {
            Verbund.METHOD_CONTRACT -> Bundle().apply {
                putInt(Verbund.KEY_CONTRACT, Verbund.CONTRACT_VERSION)
                putLong(Verbund.KEY_APP_VERSION, appVersion(ctx))
            }
            // Level B: Kontor wrote these receipts into the tax-advisor ZIP; from now on they change only as a correction.
            de.chc.rechnung.belege.BelegeHandoverContract.METHOD_MARK_EXPORTED -> Bundle().apply {
                val ids = extras?.getLongArray(de.chc.rechnung.belege.BelegeHandoverContract.KEY_IDS)?.toList().orEmpty()
                val at = extras?.getLong(de.chc.rechnung.belege.BelegeHandoverContract.KEY_AT) ?: System.currentTimeMillis()
                kotlinx.coroutines.runBlocking { de.chc.rechnung.belege.BelegeExportSource.markExported(ctx.applicationContext as de.chc.rechnung.RechnungApp, ids, at) }
                putInt(de.chc.rechnung.belege.BelegeHandoverContract.KEY_IDS, ids.size)
            }
            // M #36: Kontor's „Übungsdaten löschen“ clears the practice receipts here too (supplier starting with „TEST“).
            de.chc.rechnung.belege.BelegeHandoverContract.METHOD_DELETE_PRACTICE -> Bundle().apply {
                val n = kotlinx.coroutines.runBlocking { de.chc.rechnung.belege.BelegeExportSource.deletePracticeReceipts(ctx.applicationContext as de.chc.rechnung.RechnungApp) }
                putInt(de.chc.rechnung.belege.BelegeHandoverContract.KEY_IDS, n)
            }
            else -> null
        }
    }

    /** This app's Belege part for Kontor's mirror (export, backup), carrying the take-over it belongs to. */
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor? {
        val ctx = context ?: return null
        if (uri.path?.trimStart('/') != de.chc.rechnung.belege.BelegeHandoverContract.PATH_PART || mode != "r") return null
        val file = java.io.File(java.io.File(ctx.cacheDir, "verbund").apply { mkdirs() }, "belege-part.zip")
        val db = (ctx.applicationContext as de.chc.rechnung.RechnungApp).localDatabase.openHelper.readableDatabase
        file.outputStream().use { de.chc.rechnung.belege.BelegeTransfer.write(db, ctx.filesDir, it, KontorHandover.tookOverAt(ctx)) }
        return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun appVersion(ctx: android.content.Context): Long = runCatching {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
