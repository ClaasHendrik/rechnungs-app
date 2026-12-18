package de.chc.belege

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import de.chc.verbund.Verbund

/**
 * The Belege app's end of the App-Verbund (design §2): signature-protected (manifest), calls only. Step 2 answers
 * `contract`; the export, backup and hand-over methods follow with steps 3 and 4.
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
            else -> null
        }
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
