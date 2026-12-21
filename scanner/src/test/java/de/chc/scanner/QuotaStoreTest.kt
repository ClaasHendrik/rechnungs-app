package de.chc.scanner

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import de.chc.scanner.core.Quota
import de.chc.scanner.core.QuotaStore
import de.chc.scanner.core.Unlimited
import de.chc.verbund.Entitlements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** M #51.4: [QuotaStore] – who scans without counting, and that the counters survive a restart. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class QuotaStoreTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before fun clear() { ctx.getSharedPreferences("quota", Context.MODE_PRIVATE).edit().clear().commit() }

    private fun store(e: Entitlements?) = QuotaStore(ctx) { e }

    @Test fun testBuildIsUnlimitedUntilTheTesterTriesTheQuota() {
        if (!BuildConfig.TEST_UNLOCKED) return
        val s = store(null)
        assertEquals(Unlimited.TEST, s.unlimited())
        s.tryQuota = true
        assertNull(s.unlimited())                      // no Kontor → the free quota counts
    }

    @Test fun paidKontorWithScannerMeansUnlimited() {
        val s = store(Entitlements(base = true, scanner = true)).apply { tryQuota = true }
        assertEquals(Unlimited.KONTOR, s.unlimited())
        assertTrue(s.kontorPaid())
    }

    @Test fun kontorWithoutScannerOrUnpaidCounts() {
        assertNull(store(Entitlements(base = true, scanner = false)).apply { tryQuota = true }.unlimited())
        assertNull(store(Entitlements(base = false, scanner = true)).apply { tryQuota = true }.unlimited())
        assertFalse(store(Entitlements(base = false)).kontorPaid())
        assertFalse(store(null).kontorPaid())
    }

    @Test fun aTestUnlockedKontorDoesNotHideTheQuotaTry() {
        if (!BuildConfig.TEST_UNLOCKED) return
        assertNull(store(Entitlements(testUnlocked = true, scanner = true)).apply { tryQuota = true }.unlimited())
    }

    @Test fun aBrokenKontorAnswerNeverThrows() {
        val s = QuotaStore(ctx) { error("Kontor antwortet nicht") }.apply { tryQuota = true }
        assertNull(s.unlimited())
        assertFalse(s.kontorPaid())
    }

    @Test fun countersSurviveARestart() {
        val today = LocalDate.of(2026, 12, 20)
        val s = store(null)
        assertEquals(Quota.fresh(today), s.load(today))
        s.save(Quota("2026-12", used = 7, carry = 2))
        assertEquals(Quota("2026-12", used = 7, carry = 2), store(null).load(today))
    }
}
