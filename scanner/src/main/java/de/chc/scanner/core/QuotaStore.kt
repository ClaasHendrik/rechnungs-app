package de.chc.scanner.core

import android.content.Context
import de.chc.scanner.BuildConfig
import de.chc.verbund.Entitlements
import de.chc.verbund.KontorClient
import java.time.LocalDate

/** Keeps [Quota] in the Scanner's own preferences and decides whether counting applies at all. */
class QuotaStore(context: Context, private val kontor: () -> Entitlements? = { KontorClient.entitlements(context) }) {
    private val prefs = context.getSharedPreferences("quota", Context.MODE_PRIVATE)

    fun load(today: LocalDate = LocalDate.now()): Quota {
        val q = prefs.getString("month", null)?.let {
            Quota(it, prefs.getInt("used", 0), prefs.getInt("carry", 0), prefs.getString("windowStart", null))
        } ?: Quota.fresh(today)
        return q.rollTo(today).also { if (it != q) save(it) }
    }

    fun save(q: Quota) {
        prefs.edit().putString("month", q.month).putInt("used", q.used).putInt("carry", q.carry)
            .putString("windowStart", q.windowStart).apply()
    }

    /** Test builds count only when the tester switched „Kontingent ausprobieren“ on. */
    var tryQuota: Boolean
        get() = prefs.getBoolean("tryQuota", false)
        set(v) { prefs.edit().putBoolean("tryQuota", v).apply() }

    /** Null = the free quota applies. Asks Kontor (signature-checked) when it is installed; never throws. */
    fun unlimited(): Unlimited? {
        if (BuildConfig.TEST_UNLOCKED && !tryQuota) return Unlimited.TEST
        val e = runCatching { kontor() }.getOrNull() ?: return null
        return if (e.scanner && e.basePaid() && !(BuildConfig.TEST_UNLOCKED && e.testUnlocked)) Unlimited.KONTOR else null
    }

    /** The 7-day window needs a paid Kontor (asked once, when the user starts it). */
    fun kontorPaid(): Boolean = runCatching { kontor()?.basePaid() == true }.getOrDefault(false)
}
