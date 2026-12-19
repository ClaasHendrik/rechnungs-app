package de.chc.rechnung.round764

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.verbund.ModuleApps
import de.chc.rechnung.verbund.OpenRecordActivity
import de.chc.verbund.Verbund
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import de.chc.verbund.KontorZeitenContract as C

/** Installs the extra apps as trusted siblings (same signature) with a launcher activity each. */
internal fun installExtraApps(vararg packages: String) {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val pm = shadowOf(ctx.packageManager)
    val sig = arrayOf(Signature("00ff00ff"))
    pm.getInternalMutablePackageInfo(ctx.packageName).signatures = sig
    packages.forEach { p ->
        pm.installPackage(PackageInfo().apply { packageName = p; signatures = sig; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = p } })
        val cn = ComponentName(p, "$p.MainActivity")
        pm.addActivityIfNotPresent(cn)
        pm.addIntentFilterForActivity(cn, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
    }
}

/** Navigation storyboard proposals 1, 2, 5 (Claas 19.12.2026), Kontor side, without the UI. */
@RunWith(AndroidJUnit4::class)
class StoryboardNavTest {
    private val app = ApplicationProvider.getApplicationContext<de.chc.rechnung.RechnungApp>()

    @After fun reset() { ModuleApps.openInApp = true }

    @Test fun extraAppOpensInKontorsTaskWithTheNewEntryForm() {
        installExtraApps("de.chc.zeiten")
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(ModuleApps.openIfWanted(a, ModuleApps.ZEITEN, startNew = true))
        val i = shadowOf(a).nextStartedActivity
        assertEquals("de.chc.zeiten", i.component?.packageName ?: i.`package`)
        assertEquals(Verbund.START_NEW, i.getStringExtra(Verbund.EXTRA_START))
        assertEquals(0, i.flags and Intent.FLAG_ACTIVITY_NEW_TASK) // Back returns to Kontor
    }

    @Test fun stayInKontorOrAppMissingMeansKontorsOwnScreens() = runBlocking {
        installExtraApps("de.chc.zeiten")
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        ModuleApps.setOpenInApp(app, false)
        assertFalse(ModuleApps.openIfWanted(a, ModuleApps.ZEITEN, startNew = true))
        ModuleApps.openInApp = true
        ModuleApps.loadOpenInApp(app) // the stored choice wins
        assertFalse(ModuleApps.openInApp)
        ModuleApps.setOpenInApp(app, true)
        assertFalse(ModuleApps.openIfWanted(a, ModuleApps.BELEGE)) // not installed
        assertNull(shadowOf(a).nextStartedActivity)
    }

    @Test fun openRecordStaysInTheCallersTaskAndKnowsSupplierInvoices() = runBlocking {
        val rid = app.database.receivedInvoiceDao().upsert(de.chc.rechnung.data.ReceivedInvoice(
            storedName = "TEST.xml", originalName = "TEST.xml", receivedAt = 0L, sellerName = "TEST Ölhandel", number = "TEST-1",
            issueDate = null, dueDate = null, grandTotal = null, currency = "EUR", syntax = "CII", sourceKind = "XML"))
        OpenRecordActivity.pending.value = null
        val a = Robolectric.buildActivity(OpenRecordActivity::class.java,
            Intent(C.ACTION_OPEN_RECORD).putExtra(C.EXTRA_KIND, C.KIND_RECEIVED_INVOICE).putExtra(C.EXTRA_ID, rid)).create().get()
        val next = shadowOf(a).nextStartedActivity
        assertEquals(0, next.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        Thread.sleep(500) // the existence check runs on a background thread
        assertEquals(C.KIND_RECEIVED_INVOICE to rid, OpenRecordActivity.pending.value)
        OpenRecordActivity.pending.value = null
    }
}

/** Proposals 1 and 4 in the real UI: Mehr lists the installed apps, Start opens them, the setting keeps you in Kontor. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class StoryboardNavUiTest : GuideHarness() {
    override val zeitenModule = true

    @After fun reset() { ModuleApps.openInApp = true }

    @Test fun mehrListsInstalledAppsAndStartOpensThem() {
        seedBase()
        installExtraApps("de.chc.zeiten", "de.chc.einkauf", "de.chc.termine")
        startApp()
        goTo("Mehr")
        waitForText("Zeiten & Projekte öffnen")
        waitForText("Einkauf & Lager öffnen")
        waitForText("Termine öffnen")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Scanner öffnen")).fetchSemanticsNodes().isEmpty())
        goTo("Start")
        waitForText("Zeit erfassen")
        scrollTo(text("Zeit erfassen")); tap(text("Zeit erfassen"))
        val i = shadowOf(app).nextStartedActivity
        assertEquals(Verbund.START_NEW, i.getStringExtra(Verbund.EXTRA_START))
        assertEquals("de.chc.zeiten", i.component?.packageName ?: i.`package`)
    }

    @Test fun settingKeepsYouInKontor() {
        seedBase()
        installExtraApps("de.chc.zeiten")
        startApp()
        goTo("Zusatzbereiche")
        waitForText("Wenn die Zusatz-App da ist")
        scrollTo(text("in Kontor bleiben")); tap(text("in Kontor bleiben"))
        assertFalse(ModuleApps.openInApp)
        goTo("Start")
        waitForText("Zeit erfassen")
        scrollTo(text("Zeit erfassen")); tap(text("Zeit erfassen"))
        assertNull(shadowOf(app).nextStartedActivity)
    }
}
