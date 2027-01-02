package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What Android gets of a crash carries no texts, Kontor's own report on the phone keeps them (the rule itself: CrashWithoutTextTest in :verbund). */
@RunWith(RobolectricTestRunner::class)
class CrashHandedOnWithoutTextTest {
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    @After fun putBack() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test fun appHandsOnNoText() {
        val got = mutableListOf<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> got += e }
        RechnungApp()
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        CrashReport.install(app) // as in onCreate, after the constructor
        val error = IllegalStateException("TEST Familie Kern", RuntimeException("TEST Familie Kern"))
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), error)
        val printed = got.single().stackTraceToString()
        assertFalse(printed, "TEST" in printed)
        assertTrue("TEST Familie Kern" in CrashReport.pending(app)!!)
        CrashReport.clear(app)
        assertEquals(error.stackTrace.toList(), got.single().stackTrace.toList())
    }
}
