package de.chc.verbund

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Storyboard proposals 2 and 5 (Claas 19.12.2026): open a record in Kontor so Back returns to the calling app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenInKontorTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun installKontor() {
        val pm = shadowOf(ctx.packageManager)
        val sig = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(ctx.packageName).signatures = sig
        val p = Verbund.KONTOR_PACKAGES.first()
        pm.installPackage(PackageInfo().apply { packageName = p; signatures = sig; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = p } })
    }

    @Test fun fromAnActivityKontorOpensInTheSameTask() {
        installKontor()
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        KontorClient.openInKontor(activity, KontorZeitenContract.KIND_RECEIVED_INVOICE, 61L)
        val i = shadowOf(activity).nextStartedActivity
        assertEquals(KontorZeitenContract.ACTION_OPEN_RECORD, i.action)
        assertEquals(Verbund.KONTOR_PACKAGES.first(), i.`package`)
        assertEquals("received_invoice", i.getStringExtra(KontorZeitenContract.EXTRA_KIND))
        assertEquals(61L, i.getLongExtra(KontorZeitenContract.EXTRA_ID, 0L))
        assertEquals(0, i.flags and Intent.FLAG_ACTIVITY_NEW_TASK) // same task: Back returns to the calling app
    }

    @Test fun withoutAnActivityItNeedsATaskOfItsOwn() {
        installKontor()
        KontorClient.openInKontor(ctx, KontorZeitenContract.KIND_INVOICE, 7L)
        val i = shadowOf(ctx as android.app.Application).nextStartedActivity
        assertEquals(KontorZeitenContract.ACTION_OPEN_RECORD, i.action)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun kontorMissingOpensItsStorePage() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        KontorClient.openInKontor(activity, KontorZeitenContract.KIND_INVOICE, 7L)
        val i = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("market://details?id=" + Verbund.KONTOR_PACKAGES.first(), i.dataString)
    }
}
