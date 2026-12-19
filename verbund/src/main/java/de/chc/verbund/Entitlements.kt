package de.chc.verbund

import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * What the user's Kontor subscription unlocks (Verbund decision 3: Kontor is the shop; modules ask Kontor).
 * [validUntil] = last known end of the paid period (epoch millis, 0 = unknown); [checkedAt] = when Kontor last
 * asked Play. Generosity rule (decision 4): a module treats a feature as unlocked until [GRACE_MILLIS] after
 * [validUntil], even if Kontor could not re-check in between.
 */
data class Entitlements(
    val base: Boolean = false,
    val scanner: Boolean = false,
    val belege: Boolean = false,
    val zeiten: Boolean = false,
    val validUntil: Long = 0,
    val checkedAt: Long = 0,
    /** True in test builds without Play Billing (v1 placeholder): everything unlocked. */
    val testUnlocked: Boolean = false,
) {
    fun toBundle() = Bundle().apply {
        putInt(Verbund.KEY_CONTRACT, Verbund.CONTRACT_VERSION)
        putBoolean("base", base); putBoolean("scanner", scanner); putBoolean("belege", belege); putBoolean("zeiten", zeiten)
        putLong("validUntil", validUntil); putLong("checkedAt", checkedAt); putBoolean("testUnlocked", testUnlocked)
    }

    /** Paid main app, honouring the grace period. */
    fun basePaid(now: Long = System.currentTimeMillis()) = testUnlocked || (base && (validUntil == 0L || now <= validUntil + GRACE_MILLIS))

    companion object {
        const val GRACE_MILLIS = 30L * 24 * 60 * 60 * 1000

        fun fromBundle(b: Bundle?): Entitlements? = b?.takeIf { it.containsKey("base") }?.let {
            Entitlements(
                base = it.getBoolean("base"), scanner = it.getBoolean("scanner"), belege = it.getBoolean("belege"),
                zeiten = it.getBoolean("zeiten"), validUntil = it.getLong("validUntil"), checkedAt = it.getLong("checkedAt"),
                testUnlocked = it.getBoolean("testUnlocked"),
            )
        }
    }
}

/** A module's view of Kontor on this device. */
object KontorClient {
    /** Installed, trusted Kontor package, or null. */
    fun kontorPackage(context: Context): String? = Verbund.findSibling(context, Verbund.KONTOR_PACKAGES)

    /** Kontor's entitlements, or null if Kontor is missing, untrusted or too old. */
    fun entitlements(context: Context): Entitlements? =
        kontorPackage(context)?.let { Entitlements.fromBundle(Verbund.call(context, it, Verbund.METHOD_ENTITLEMENTS)) }

    /** Kontor's Kleinunternehmer flag, or null if unknown. */
    fun kleinunternehmer(context: Context): Boolean? = kontorPackage(context)?.let { pkg ->
        Verbund.call(context, pkg, Verbund.METHOD_TAX_STATUS)?.takeIf { it.containsKey(Verbund.KEY_KLEINUNTERNEHMER) }
            ?.getBoolean(Verbund.KEY_KLEINUNTERNEHMER)
    }

    /**
     * Opens Kontor from a sibling app – one record ([kind]/[id], ACTION_OPEN_RECORD) or just Kontor's start – and its
     * store page when Kontor is missing (storyboard proposals 2 and 5, Claas 19.12.2026). Called from an Activity, Kontor
     * opens in the same task, so Back returns to the app you came from; from elsewhere it needs a task of its own.
     * An older Kontor without the record entry simply opens as usual.
     */
    fun openInKontor(context: Context, kind: String? = null, id: Long = 0L) {
        // getLaunchIntentForPackage sets NEW_TASK itself; from an Activity it is taken away again (same task, Back returns).
        fun Intent.task() = apply {
            if (context is android.app.Activity) flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv() else addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val trusted = kontorPackage(context)
        if (kind != null && trusted != null) {
            val opened = runCatching {
                context.startActivity(Intent(KontorZeitenContract.ACTION_OPEN_RECORD).setPackage(trusted)
                    .putExtra(KontorZeitenContract.EXTRA_KIND, kind).putExtra(KontorZeitenContract.EXTRA_ID, id).task())
            }.isSuccess
            if (opened) return
        }
        val pkg = Verbund.KONTOR_PACKAGES.firstOrNull { Verbund.isInstalled(context, it) }
        val launch = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
        if (launch == null || runCatching { context.startActivity(launch.task()) }.isFailure) Verbund.openKontorStorePage(context)
    }
}
