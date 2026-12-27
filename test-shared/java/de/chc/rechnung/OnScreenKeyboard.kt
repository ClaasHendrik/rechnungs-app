package de.chc.rechnung

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat

/**
 * The on-screen keyboard as Android 15 and newer report it to an app: the window keeps its size, the keyboard only comes
 * as an inset, [heightDp] high from the lower edge. 0 = closed. [barDp]: Android's own bar at the bottom, below the keyboard.
 */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.keyboard(heightDp: Int, barDp: Int = 0) {
    runOnUiThread {
        val d = activity.resources.displayMetrics.density
        fun low(dp: Int) = Insets.of(0, 0, 0, (dp * d).toInt())
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.navigationBars(), low(barDp))
            .setInsets(WindowInsetsCompat.Type.ime(), low(heightDp)).setVisible(WindowInsetsCompat.Type.ime(), heightDp > 0).build()
        activity.findViewById<ViewGroup>(android.R.id.content).dispatchApplyWindowInsets(insets.toWindowInsets()!!)
    }
    waitForIdle()
}
