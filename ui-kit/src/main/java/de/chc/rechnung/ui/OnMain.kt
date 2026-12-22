package de.chc.rechnung.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Navigation and screen callbacks after a database call: back on the main thread first. A coroutine can resume on the
 * database's thread (seen in the Compose test tool: "setCurrentState must be called on the main thread").
 * Wrap only the navigation, not the database work.
 */
suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main) { block() }
