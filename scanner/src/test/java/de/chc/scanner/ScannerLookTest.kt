package de.chc.scanner

import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.StyleChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M #34: the Scanner's look comes from Kontor; without Kontor it falls back to the defaults. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScannerLookTest {
    @Test fun withoutKontorTheDefaultsApply() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ScannerApplication>()
        app.getSharedPreferences("scanner_look", 0).edit().putString(StyleChoice.KEY, "drive_in").apply()
        app.refreshLook() // no Kontor installed in the test
        assertEquals(StyleChoice.DEFAULT, app.uiChoice(StyleChoice.KEY, "x").first())
        assertEquals(DarkChoice.SYSTEM, app.uiChoice(DarkChoice.KEY, "x").first())
        assertEquals(StyleChoice.DEFAULT, app.getSharedPreferences("scanner_look", 0).getString(StyleChoice.KEY, null))
    }
}
