package de.chc.rechnung.guide

import android.content.pm.PackageInfo
import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M #43: renders of Kontor's side for the navigation storyboard Kontor ↔ extra apps (Start with „Beleg erfassen“ /
 * „Zeit erfassen“, Mehr, Zusatzbereiche with the Zusatz-Apps list). Belege, Zeiten and Einkauf count as installed
 * (same signing key), the Scanner as not installed. Only renders, no behaviour asserted beyond the texts being there.
 */
abstract class GuideStoryboardBase : GuideHarness() {
    protected abstract val phone: Boolean
    override val zeitenModule = true
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun installSiblings() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = shadowOf(ctx.packageManager)
        val sig = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(ctx.packageName).signatures = sig
        listOf("de.chc.belege", "de.chc.zeiten", "de.chc.einkauf").forEach { p ->
            pm.installPackage(PackageInfo().apply { packageName = p; signatures = sig; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = p } })
        }
    }

    @Test fun kontorSide() {
        seedBase()
        installSiblings()
        startApp()
        goTo("Start")
        waitForText("Beleg erfassen")
        shot(n("NAV_01_start"))
        goTo("Mehr")
        waitForText("Zusatzbereiche")
        scrollTo(text("Zusatzbereiche"))
        shot(n("NAV_02_mehr"))
        goTo("Zusatzbereiche")
        waitForText("Zusatz-Apps")
        scrollTo(text("Einkauf & Lager"))
        shot(n("NAV_03_zusatz_apps"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class GuideStoryboardTabletTest : GuideStoryboardBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideStoryboardPhoneTest : GuideStoryboardBase() { override val phone = true }
