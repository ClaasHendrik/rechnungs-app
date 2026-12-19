package de.chc.rechnung.ui.theme

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

/** Same minimum as Kontor's start screen (0.9.7, Claas 06.12.2026): long enough for the logos to register. */
const val KONTOR_SPLASH_MIN_MS = 750L

/**
 * Start screen like Kontor's in the extra apps (M #40, Claas 19.12.2026). Call before `super.onCreate`, with the
 * launcher activity on `Theme.<App>.Starting`. Held [KONTOR_SPLASH_MIN_MS] on a fresh start only; after a
 * configuration change or restored state it is not held.
 */
fun Activity.installKontorSplash(savedInstanceState: Bundle?) {
    val splash = installSplashScreen()
    if (savedInstanceState == null) {
        val shownAt = SystemClock.uptimeMillis()
        splash.setKeepOnScreenCondition { SystemClock.uptimeMillis() - shownAt < KONTOR_SPLASH_MIN_MS }
    }
}
