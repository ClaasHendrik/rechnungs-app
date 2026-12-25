package de.chc.rechnung.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Clock, battery and navigation buttons in dark or light, so that they stay readable. Over a see-through bar they follow
 * the look of the app ([dark], so also „Immer dunkel“ and „Immer hell“), over a bar with a colour of its own that colour.
 * At the top of the page is the title bar; some styles have a dark one in the light look as well: [titleBar].
 * Only the icons change here, no bar and no layout.
 */
@Composable
internal fun SystemBarIcons(dark: Boolean, titleBar: LookExtras) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = view.context.activity()?.window ?: return
    // A title bar with a background of its own is dark where its text is light.
    val darkTop = titleBar.barContent?.takeIf { titleBar.barBrush != null }?.let { it.luminance() > 0.5f } ?: dark
    SideEffect {
        val icons = WindowCompat.getInsetsController(window, window.decorView)
        // From Android 15 on every page is drawn behind both bars, whatever colour the window names. (Behind three
        // navigation buttons Android then puts a light or dark veil, chosen by the colour of the icons.)
        val behindBars = Build.VERSION.SDK_INT >= 35
        @Suppress("DEPRECATION")
        icons.isAppearanceLightStatusBars = if (behindBars) !darkTop else isLight(window.statusBarColor, darkTop)
        @Suppress("DEPRECATION")
        icons.isAppearanceLightNavigationBars = if (behindBars) !dark else isLight(window.navigationBarColor, dark)
    }
}

/** Is it light behind the icons? A bar that lets most of the page through is as light as the page. */
private fun isLight(bar: Int, dark: Boolean): Boolean = Color(bar).let { if (it.alpha > 0.5f) it.luminance() > 0.5f else !dark }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
