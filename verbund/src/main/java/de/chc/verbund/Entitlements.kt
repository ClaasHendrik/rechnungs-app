package de.chc.verbund

import android.content.Context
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
}
