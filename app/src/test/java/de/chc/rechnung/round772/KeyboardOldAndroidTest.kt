package de.chc.rechnung.round772

import android.graphics.Rect
import android.view.View
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Before Android 15: the keyboard goes through the window's real frame (DecorView), as Android's window manager reports it there:
 * content insets with the keyboard, stable insets without, visible insets with it (PhoneWindowManager/DisplayPolicy: visible frame =
 * mCurrent, also with adjustResize). How much room is left with the window alone, and how much inside `RechnungTheme`?
 */
@RunWith(AndroidJUnit4::class) @Config(qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardOldAndroidTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private var ime: WindowInsets? = null; private var outer: LayoutCoordinates? = null; private var inner: LayoutCoordinates? = null; private var bare: LayoutCoordinates? = null; private var form: LayoutCoordinates? = null
    private fun LayoutCoordinates?.end() = this!!.positionInWindow().y + size.height

    @OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun pages(v: View): List<androidx.compose.ui.platform.ViewRootForTest> = listOfNotNull(v as? androidx.compose.ui.platform.ViewRootForTest) + ((v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).flatMap { pages(g.getChildAt(it)) } } ?: emptyList())

    @OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun left(edgeToEdge: Boolean, bar: Int = 24, keyboard: Int = 300): Pair<Int, Int> {
        val a = compose.activity; val d = a.resources.displayMetrics.density
        a.runOnUiThread { a.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); if (edgeToEdge) a.enableEdgeToEdge() }
        compose.setContent { Box(Modifier.fillMaxSize().onGloballyPositioned { outer = it }) { Box(Modifier.fillMaxSize().imePadding().onGloballyPositioned { bare = it }); RechnungTheme { ime = WindowInsets.ime; Box(Modifier.fillMaxSize().onGloballyPositioned { inner = it }) { Box(Modifier.fillMaxSize().imePadding().onGloballyPositioned { form = it }) } } } }
        compose.waitForIdle(); var reported = 0; val got = mutableListOf<String>(); var formEnd = 0f; var bareEnd = 0f; var window = 0f; var page = 0f; val high = a.window.decorView.height
        a.runOnUiThread { // what arrives inside the frame, asked beside Compose's own listener
            val probe = View(a); (a.findViewById<View>(android.R.id.content) as android.view.ViewGroup).addView(probe, 0, android.view.ViewGroup.LayoutParams(1, 1))
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(probe) { _, w -> got += "ime ${w.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom}, system ${w.systemWindowInsetBottom}"; w }
            val decor = a.window.decorView; val b = (bar * d).toInt(); val k = (keyboard * d).toInt()
            if (android.os.Build.VERSION.SDK_INT < 30) {
                // Without the sliding (which the library plays itself before Android 11): the value it ends with, at once.
                pages(decor).forEach { androidx.core.view.ViewCompat.setWindowInsetsAnimationCallback(it as View, null) }
                val info = View::class.java.getDeclaredField("mAttachInfo").apply { isAccessible = true }.get(decor)!!
                fun rect(name: String, bottom: Int) = (info.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(info) as Rect).set(0, 0, 0, bottom)
                rect("mContentInsets", k); rect("mStableInsets", b); rect("mVisibleInsets", k)
                val root = View::class.java.getDeclaredMethod("getViewRootImpl").apply { isAccessible = true }.invoke(decor)!!
                val all = root.javaClass.getDeclaredMethod("getWindowInsets", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(root, true) as android.view.WindowInsets
                decor.dispatchApplyWindowInsets(all)
            } else decor.dispatchApplyWindowInsets(android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, b)).setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, k))
                .setVisible(android.view.WindowInsets.Type.ime(), true).build().let { w -> // what adjustResize adds before the frame sees it
                    if (edgeToEdge) w else android.view.WindowInsets.Builder(w).setSystemWindowInsets(android.graphics.Insets.of(0, 0, 0, k)).build() })
            // Laid out at once, before the test's window service, which knows no keyboard, takes it back.
            repeat(3) { Snapshot.sendApplyNotifications(); decor.measure(View.MeasureSpec.makeMeasureSpec(decor.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(high, View.MeasureSpec.EXACTLY)); decor.layout(0, 0, decor.width, high); pages(decor).forEach { it.measureAndLayoutForTest() } }
            reported = ime!!.getBottom(compose.density); println("ZZ ime for Compose $reported px, for a plain view " + pages(decor).map { p -> androidx.core.view.ViewCompat.getRootWindowInsets(p as? View ?: decor)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()) } + " got ${got}")
            window = outer.end(); page = inner.end(); formEnd = form.end(); bareEnd = bare.end()
        }
        val out = ((high - window) / d).toInt() to ((high - page) / d).toInt()
        println("ZZ Android ${android.os.Build.VERSION.SDK_INT}, edge to edge $edgeToEdge: keyboard $keyboard dp; the window itself leaves ${out.first} dp free below, the page ends ${out.second} dp above the lower edge")
        println("ZZ   a form with imePadding of its own (Einkauf, Termine): in the theme ${((high - formEnd) / d).toInt()} dp, before the repair ${((high - bareEnd) / d).toInt()} dp")
        assertEquals("a form with imePadding of its own", out.second, ((high - formEnd) / d).toInt()); return out
    }

    @Test @Config(sdk = [26]) fun android8() = assertEquals("no second gap", 300, left(false).second)
    @Test @Config(sdk = [28]) fun android9() = assertEquals("no second gap", 300, left(false).second)
    @Test @Config(sdk = [29]) fun android10() = assertEquals("no second gap", 300, left(false).second)
    @Test @Config(sdk = [34]) fun android14() = assertEquals("no second gap", 300, left(false).second)
    @Test @Config(sdk = [26]) fun android8BelegeAndZeiten() = assertEquals("no second gap", 300, left(true).second)
    @Test @Config(sdk = [29]) fun android10BelegeAndZeiten() = assertEquals("no second gap", 300, left(true).second)
    @Test @Config(sdk = [34]) fun android14BelegeAndZeiten() = assertEquals("no second gap", 300, left(true).second)
}
