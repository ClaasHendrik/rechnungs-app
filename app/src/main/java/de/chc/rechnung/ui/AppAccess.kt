package de.chc.rechnung.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import de.chc.rechnung.RechnungApp

/** Small convenience for Composables to reach the hand-rolled dependency container. */
@Composable
fun rechnungApp(): RechnungApp = LocalContext.current.applicationContext as RechnungApp
