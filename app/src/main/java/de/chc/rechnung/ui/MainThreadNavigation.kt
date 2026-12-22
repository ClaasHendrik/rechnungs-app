package de.chc.rechnung.ui

import android.os.Handler
import android.os.Looper
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder

/**
 * Every page change of the app goes through [go] and [back]. NavController insists on the main thread. On a phone the
 * callbacks already run there and nothing changes; in Compose tests a coroutine can resume on Room's thread after a
 * database call, and a direct navigate() then throws "setCurrentState must be called on the main thread".
 */
fun NavHostController.go(route: String, builder: NavOptionsBuilder.() -> Unit = {}) = onMainThread { navigate(route, builder) }

fun NavHostController.back() = onMainThread { popBackStack() }

fun NavHostController.back(route: String, inclusive: Boolean) = onMainThread { popBackStack(route, inclusive) }

/** Runs [block] at once on the main thread, otherwise posts it there (the order of calls is kept). */
private fun onMainThread(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) block() else Handler(Looper.getMainLooper()).post { block() }
}
