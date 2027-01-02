package de.chc.belege

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What Android gets of a crash in this app carries no texts (the rule itself: CrashWithoutTextTest in :verbund). */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class CrashHandedOnWithoutTextTest {
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    @After fun putBack() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test fun appHandsOnNoText() {
        val got = mutableListOf<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> got += e }
        de.chc.rechnung.RechnungApp()
        val error = IllegalStateException("TEST Familie Kern", RuntimeException("TEST Familie Kern"))
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), error)
        val printed = got.single().stackTraceToString()
        assertFalse(printed, "TEST" in printed)
        assertEquals(error.stackTrace.toList(), got.single().stackTrace.toList())
    }
}
