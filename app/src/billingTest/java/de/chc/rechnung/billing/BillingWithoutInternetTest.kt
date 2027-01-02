package de.chc.rechnung.billing

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.google.android.datatransport.Encoding
import com.google.android.datatransport.Event
import com.google.android.datatransport.Transformer
import com.google.android.datatransport.cct.CCTDestination
import com.google.android.datatransport.runtime.TransportRuntime
import de.chc.rechnung.ui.screens.licensesText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Trial, only with `-Pbilling`: Google's library in a Kontor without INTERNET. Android answers a connection attempt of such an
 * app with a SecurityException; Robolectric does not, so the test does it. What a real phone with the Play Store does is not
 * shown here.
 */
@RunWith(RobolectricTestRunner::class)
class BillingWithoutInternetTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun permissions() = context.packageManager
        .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()

    @Test fun `billing yes, internet no`() {
        assertTrue("com.android.vending.BILLING" in permissions())
        assertTrue(Manifest.permission.INTERNET !in permissions())
        assertTrue(licensesText(context).contains("Google Play Billing Library"))
    }

    @Test fun `a phone without a Play Store gets an answer instead of a crash`() {
        val answer = CountDownLatch(1)
        var code: Int? = null
        val client = BillingClient.newBuilder(context).setListener { _, _ -> }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).build()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) { code = result.responseCode; answer.countDown() }
            override fun onBillingServiceDisconnected() {}
        })
        repeat(50) { if (answer.count > 0) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) } }
        assertEquals(BillingClient.BillingResponseCode.BILLING_UNAVAILABLE, code)
        client.endConnection()
    }

    @Test fun `the log upload fails without closing the app`() {
        val tries = AtomicInteger()
        val crash = arrayOfNulls<Throwable>(1)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> crash[0] = e }
        runCatching {
            URL.setURLStreamHandlerFactory { protocol ->
                if (protocol != "https") null else object : URLStreamHandler() {
                    override fun openConnection(u: URL): URLConnection {
                        tries.incrementAndGet()
                        throw SecurityException("Permission denied (missing INTERNET permission?)")
                    }
                }
            }
        }.getOrThrow()
        try {
            TransportRuntime.initialize(context)
            val runtime = TransportRuntime.getInstance()
            val stored = CountDownLatch(1)
            var error: Exception? = null
            runtime.newFactory(CCTDestination.INSTANCE)
                .getTransport("TEST", String::class.java, Encoding.of("proto"), Transformer<String, ByteArray> { it.toByteArray() })
                .schedule(Event.ofData("TEST")) { e -> error = e; stored.countDown() }
            assertTrue(stored.await(10, TimeUnit.SECONDS))
            assertNull(error)
            val done = CountDownLatch(1)
            val target = com.google.android.datatransport.runtime.TransportContext.builder()
                .setBackendName(CCTDestination.INSTANCE.name).setExtras(CCTDestination.INSTANCE.extras).build()
            runtime.uploader.upload(target, 1) { done.countDown() }
            assertTrue(done.await(10, TimeUnit.SECONDS))
            Thread.sleep(500)
            assertTrue("the upload was really tried", tries.get() > 0)
            assertNull("no crash", crash[0])
            println("TRIES ${tries.get()} LOG " + ShadowLog.getLogs().filter { it.tag.startsWith("TRuntime") }.map { it.tag + ": " + it.msg + " " + it.throwable })
        } finally { Thread.setDefaultUncaughtExceptionHandler(before) }
    }
}
