package de.chc.verbund

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle

/**
 * The contract between the Kontor apps on one device (design: docs/planung/CHC-KON-App-Verbund-261218-v1.md).
 *
 * - Each app that offers data runs a ContentProvider at [authority] (`<package>.verbund`) that requires
 *   [PERMISSION] (protectionLevel `signature`, declared by this library in every app). Calls go through
 *   `ContentResolver.call(uri, method, arg, extras)` and answer with a [Bundle].
 * - Every answer carries [KEY_CONTRACT] = the provider's [CONTRACT_VERSION]. A caller that needs a newer version
 *   than the provider offers says „Bitte aktualisieren Sie …“ – reading never breaks.
 * - Keys and method names never change meaning; new ones are added with a higher [CONTRACT_VERSION].
 */
object Verbund {
    const val CONTRACT_VERSION = 1
    const val PERMISSION = "de.chc.kontor.permission.VERBUND"

    /** Package names of the family (normal app first, then the „unterwegs“ test variant signed with a temp key). */
    val KONTOR_PACKAGES = listOf("de.chc.rechnung", "de.chc.rechnung.unterwegs")
    val SCANNER_PACKAGES = listOf("de.chc.scanner", "de.chc.scanner.unterwegs")
    val BELEGE_PACKAGES = listOf("de.chc.belege", "de.chc.belege.unterwegs")
    val ZEITEN_PACKAGES = listOf("de.chc.zeiten", "de.chc.zeiten.unterwegs")
    val EINKAUF_PACKAGES = listOf("de.chc.einkauf", "de.chc.einkauf.unterwegs")
    val TERMINE_PACKAGES = listOf("de.chc.termine", "de.chc.termine.unterwegs")

    /**
     * Added 19.12. (storyboard proposal 1): Kontor's „Beleg erfassen“ / „Zeit erfassen“ open the extra app with
     * [EXTRA_START] = [START_NEW]; the app opens its new-entry form, and Back from there returns to Kontor.
     */
    const val EXTRA_START = "de.chc.kontor.extra.START"
    const val START_NEW = "new"

    /**
     * Added 20.12. (Claas, Termine „D“): Kontor opens Termine's new-appointment form with a customer and/or order
     * already chosen. [EXTRA_FROM_KONTOR] tells an extra app it runs in Kontor's task, so its „Kontor“ button just goes back.
     */
    const val EXTRA_CUSTOMER_ID = "de.chc.kontor.extra.CUSTOMER_ID"
    const val EXTRA_ORDER_ID = "de.chc.kontor.extra.ORDER_ID"
    const val EXTRA_FROM_KONTOR = "de.chc.kontor.extra.FROM_KONTOR"

    fun authority(packageName: String) = "$packageName.verbund"
    fun providerUri(packageName: String): Uri = Uri.parse("content://${authority(packageName)}")

    // ---- methods (ContentResolver.call) ----
    /** Any provider: answers [KEY_CONTRACT] and [KEY_APP_VERSION]. */
    const val METHOD_CONTRACT = "contract"
    /** Kontor: what is unlocked (see [Entitlements]). */
    const val METHOD_ENTITLEMENTS = "entitlements"
    /** Kontor: business tax status – [KEY_KLEINUNTERNEHMER]. */
    const val METHOD_TAX_STATUS = "business.taxStatus"

    // ---- keys ----
    const val KEY_CONTRACT = "contract"
    const val KEY_APP_VERSION = "appVersion"
    const val KEY_KLEINUNTERNEHMER = "kleinunternehmer"

    /**
     * True if [packageName] is installed and signed with the same certificate as the calling app – the same rule the
     * `signature` permission applies, checked up front so the UI can say „installiert“ only when the channel works.
     */
    fun isTrustedSibling(context: Context, packageName: String): Boolean = runCatching {
        val pm = context.packageManager
        pm.getPackageInfo(packageName, 0)
        pm.checkSignatures(context.packageName, packageName) == PackageManager.SIGNATURE_MATCH
    }.getOrDefault(false)

    /** True if [packageName] is installed at all (signed by anyone) – to tell „nicht installiert“ from „andere Version“. */
    fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        else @Suppress("DEPRECATION") context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    /** First installed, trusted package of [candidates] (normal app preferred), or null. */
    fun findSibling(context: Context, candidates: List<String>): String? = candidates.firstOrNull { isTrustedSibling(context, it) }

    /**
     * Calls [method] on the provider of [packageName]; null if it is missing, refuses or fails (never throws).
     * Calls to Kontor carry the restore mark of the app's pages ([KontorMark]).
     */
    fun call(context: Context, packageName: String, method: String, arg: String? = null, extras: Bundle? = null): Bundle? {
        val kontor = packageName in KONTOR_PACKAGES
        val sent = if (kontor) KontorMark.carry(extras) else extras
        val answer = runCatching { context.contentResolver.call(providerUri(packageName), method, arg, sent) }.getOrNull() ?: return null
        return if (kontor) KontorMark.receive(answer) else answer
    }

    /** Opens Kontor in its own task (the „Kontor“ button of an extra app that was not started from Kontor); false if missing. */
    fun openKontor(context: Context): Boolean {
        val pkg = findSibling(context, KONTOR_PACKAGES) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    /** Opens Kontor's store page (the shared „Kontor installieren / aktualisieren“ button of every extra app). */
    fun openKontorStorePage(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + KONTOR_PACKAGES.first()))
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
