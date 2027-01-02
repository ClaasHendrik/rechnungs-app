package de.chc.rechnung.verbund

import android.content.Context
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import de.chc.rechnung.data.BusinessSettingsRepository
import de.chc.verbund.KontorMark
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

    /**
     * Every answer is stamped with the restore mark. A write from an app whose pages are older than the last restore is
     * refused and nothing is written ([RestoreMark]); an older app sends no mark and is served as before.
     */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        if (RestoreMark.isRead(method, arg)) return stamped(ctx, answer(ctx, method, arg, extras))
        return RestoreMark.writing {
            val theirs = extras?.getString(KontorMark.KEY_MARK)
            if (theirs != null && theirs != RestoreMark.current(ctx)) stamped(ctx, Bundle().apply { putBoolean(KontorMark.KEY_REFUSED, true) })
            else stamped(ctx, answer(ctx, method, arg, extras))
        }
    }

    private fun stamped(ctx: Context, b: Bundle?) = b?.apply { putString(KontorMark.KEY_MARK, RestoreMark.current(ctx)) }

    private fun answer(ctx: Context, method: String, arg: String?, extras: Bundle?): Bundle? {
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
            // Belege move (Z, design §8): what Kontor holds, and the Belege app's confirmation after a checked import.
            de.chc.rechnung.belege.BelegeHandoverContract.METHOD_INFO -> Bundle().apply {
                val db = (ctx.applicationContext as de.chc.rechnung.RechnungApp).database.openHelper.readableDatabase
                putString(de.chc.rechnung.belege.BelegeHandoverContract.KEY_SUMMARY, de.chc.rechnung.belege.BelegeTransfer.summary(db, ctx.filesDir).toJson().toString())
                putLong(de.chc.rechnung.belege.BelegeHandoverContract.KEY_MOVED_AT, BelegeMoved.movedAt(ctx))
            }
            de.chc.rechnung.belege.BelegeHandoverContract.METHOD_CONFIRM -> Bundle().apply {
                BelegeMoved.confirm(ctx)
                putLong(de.chc.rechnung.belege.BelegeHandoverContract.KEY_MOVED_AT, BelegeMoved.movedAt(ctx))
            }
            // Bank matching in the Belege app (Z, step 5): open invoices out, one checked payment in.
            de.chc.rechnung.belege.KontorBankContract.METHOD_OPEN_INVOICES -> Bundle().apply {
                val app = ctx.applicationContext as de.chc.rechnung.RechnungApp
                putString(de.chc.rechnung.belege.KontorBankContract.KEY_JSON,
                    de.chc.rechnung.belege.KontorBankContract.toJson(runBlocking { de.chc.rechnung.domain.OpenInvoiceList.load(app) }))
            }
            de.chc.rechnung.belege.KontorBankContract.METHOD_BOOK_PAYMENT -> BelegeBankBooking.book(ctx.applicationContext as de.chc.rechnung.RechnungApp, extras)
            // M #37: the Belege app takes over the look (style, dark mode, font); read-only.
            de.chc.rechnung.belege.KontorLookContract.METHOD -> Bundle().apply {
                val settings = (ctx.applicationContext as de.chc.rechnung.RechnungApp).settingsRepository
                de.chc.rechnung.belege.KontorLookContract.CHOICES.forEach { (key, default) -> putString(key, runBlocking { settings.uiChoice(key, default).first() }) }
            }
            // Zeiten app (S, KontorZeitenContract, Z #38).
            in KontorZeitenHandlers.METHODS -> KontorZeitenHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg, extras)
            // Einkauf app (Z, KontorEinkaufContract by S): Einkauf's data lives in Kontor's database.
            in KontorEinkaufHandlers.METHODS -> KontorEinkaufHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg, extras)
            in KontorBelegeHandlers.METHODS -> KontorBelegeHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg, extras)
            in KontorLagerHandlers.METHODS -> KontorLagerHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg, extras)
            // Termine app (S, KontorTermineContract, schema 41).
            in KontorTermineHandlers.METHODS -> KontorTermineHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg, extras)
            // Record matching for the Scanner (S, KontorKontakteContract, M #48.2).
            in KontorKontakteHandlers.METHODS -> KontorKontakteHandlers.call(ctx.applicationContext as de.chc.rechnung.RechnungApp, method, arg)
            else -> null
        }
    }

    /** The Belege part as ZIP (repeatable: written fresh on every request). Read access needs the Verbund permission. */
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor? {
        val ctx = context ?: return null
        // The Zeiten part (S): same rules as the Belege part.
        if (uri.path?.trimStart('/') == de.chc.rechnung.zeiten.ZeitenHandoverContract.PATH_PART && mode == "r") {
            val file = java.io.File(java.io.File(ctx.cacheDir, "verbund").apply { mkdirs() }, "zeiten-handover.zip")
            val zdb = (ctx.applicationContext as de.chc.rechnung.RechnungApp).database.openHelper.readableDatabase
            file.outputStream().use { de.chc.rechnung.zeiten.ZeitenTransfer.write(zdb, it) }
            return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        }
        if (uri.path?.trimStart('/') != de.chc.rechnung.belege.BelegeHandoverContract.PATH_PART || mode != "r") return null
        val dir = java.io.File(ctx.cacheDir, "verbund").apply { mkdirs() }
        val file = java.io.File(dir, "belege-handover.zip")
        val db = (ctx.applicationContext as de.chc.rechnung.RechnungApp).database.openHelper.readableDatabase
        file.outputStream().use { de.chc.rechnung.belege.BelegeTransfer.write(db, ctx.filesDir, it) }
        return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
