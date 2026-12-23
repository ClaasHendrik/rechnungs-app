package de.chc.verbund

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 770: missing, other key, too old, silent and connected are told apart. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KontorConnectionTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    class Answers : android.content.ContentProvider() {
        override fun onCreate() = true
        override fun call(method: String, arg: String?, extras: Bundle?): Bundle = Bundle().apply { putInt(Verbund.KEY_CONTRACT, 1) }
        override fun query(u: android.net.Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = null
        override fun getType(u: android.net.Uri): String? = null
        override fun insert(u: android.net.Uri, v: android.content.ContentValues?) = null
        override fun delete(u: android.net.Uri, s: String?, a: Array<out String>?) = 0
        override fun update(u: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<out String>?) = 0
    }

    private fun kontor(version: Long, key: String = "00ff00ff") {
        val pm = shadowOf(ctx.packageManager)
        pm.getInternalMutablePackageInfo(ctx.packageName).signatures = arrayOf(Signature("00ff00ff"))
        val p = Verbund.KONTOR_PACKAGES.first()
        pm.installPackage(PackageInfo().apply { packageName = p; longVersionCode = version; signatures = arrayOf(Signature(key))
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = p } })
    }

    @Test fun everyStateIsToldApart() {
        assertEquals(KontorConnection.State.MISSING, KontorConnection.check(ctx))
        kontor(KontorConnection.NEEDS_KONTOR, key = "1234")
        assertEquals(KontorConnection.State.OTHER_KEY, KontorConnection.check(ctx))
        kontor(KontorConnection.NEEDS_KONTOR - 1)
        assertEquals(KontorConnection.State.TOO_OLD, KontorConnection.check(ctx))
        kontor(KontorConnection.NEEDS_KONTOR)
        assertEquals(KontorConnection.State.SILENT, KontorConnection.check(ctx))
        Robolectric.buildContentProvider(Answers::class.java).create(Verbund.authority(Verbund.KONTOR_PACKAGES.first()))
        assertEquals(KontorConnection.State.CONNECTED, KontorConnection.check(ctx))
    }
}
