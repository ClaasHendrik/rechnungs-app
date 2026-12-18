package de.chc.rechnung.verbund

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import de.chc.rechnung.data.BusinessSettingsRepository
import de.chc.verbund.Entitlements
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * App-Verbund (S, 18.12.2026): Kontor's side of the contract for its sibling apps (Scanner, later Belege/Zeiten).
 * Guarded by the signature permission [Verbund.PERMISSION] in the manifest – only apps with Kontor's key may call it.
 * Only `call()` is used; no tables are exposed.
 */
class KontorVerbundProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        return when (method) {
            Verbund.METHOD_CONTRACT -> Bundle().apply {
                putInt(Verbund.KEY_CONTRACT, Verbund.CONTRACT_VERSION)
                putLong(Verbund.KEY_APP_VERSION, runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode }.getOrDefault(0L))
            }
            // v1 placeholder until Play Billing (Verbund decision 7, M #28 point 7): everything unlocked, marked as test.
            Verbund.METHOD_ENTITLEMENTS -> Entitlements(
                base = true, scanner = true, belege = true, zeiten = true, validUntil = 0L,
                checkedAt = System.currentTimeMillis(), testUnlocked = true,
            ).toBundle()
            Verbund.METHOD_TAX_STATUS -> Bundle().apply {
                val s = runBlocking { BusinessSettingsRepository(ctx).settingsFlow.first() }
                putBoolean(Verbund.KEY_KLEINUNTERNEHMER, s.isKleinunternehmer)
            }
            else -> null
        }
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
