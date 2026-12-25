package de.chc.einkauf

import android.content.Context
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.PendingRequests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import de.chc.verbund.KontorEinkaufContract as C

/** Sends as [KontorEinkaufSource] does ([PendingRequests.ask]); Kontor stores at once per key and answers after [go]. */
private class SlowKontor(private val context: Context, base: FakeEinkaufSource) : EinkaufSource by base {
    val inside = CountDownLatch(1); val go = CountDownLatch(1); val byKey = LinkedHashMap<String, C.Supplier>()
    override suspend fun saveSupplier(t: C.Supplier): C.Answer<C.Supplier> = C.answer(
        C.json(PendingRequests.ask(context, C.SAVE_SUPPLIER + C.supplierJson(t)) { e ->
            val stored = synchronized(byKey) { byKey.getOrPut(e.getString(PendingRequests.EXTRA)!!) { t.copy(id = 100L + byKey.size) } }
            inside.countDown(); go.await(30, TimeUnit.SECONDS)
            C.bundle(C.okJson(C.supplierJson(stored)))
        }), C::supplier)
}

/** The phone is turned while Kontor stores a new supplier: one supplier, not two. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufTurnWhileSavingTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val restore = StateRestorationTester(rule)
    private lateinit var kontor: SlowKontor

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        val key = arrayOf(android.content.pm.Signature("00ff00ff")); val pm = org.robolectric.Shadows.shadowOf(app.packageManager)
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        pm.installPackage(android.content.pm.PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key; @Suppress("DEPRECATION") run { versionCode = 770 }
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "de.chc.rechnung" } })
        kontor = SlowKontor(app, FakeEinkaufSource())
        app.source = kontor
        app.kontor = { KontorState.CONNECTED }
        restore.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }
        rule.waitForIdle()
    }

    @Test fun oneSupplier() {
        rule.onNodeWithText("Neuer Lieferant", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput("TEST Kaffeerösterei")
        val save = hasText("Speichern") and hasClickAction()
        rule.onNode(save).performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(kontor.inside.await(30, TimeUnit.SECONDS))
        restore.emulateSavedInstanceStateRestore(); rule.waitForIdle()
        kontor.go.countDown()
        repeat(20) { Thread.sleep(50); rule.waitForIdle() }
        val formStillOpen = rule.onAllNodes(save).fetchSemanticsNodes().isNotEmpty()
        println("FORM STILL OPEN AFTER THE TURN: $formStillOpen")
        if (formStillOpen) { rule.onNode(save).performScrollTo().performClick(); repeat(20) { Thread.sleep(50); rule.waitForIdle() } }
        assertEquals("one supplier in Kontor", 1, kontor.byKey.size)
    }
}
