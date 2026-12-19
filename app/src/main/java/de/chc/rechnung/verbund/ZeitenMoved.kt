package de.chc.rechnung.verbund

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.Text
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Kontor's side of the Zeiten move (S, same as Z's BelegeMoved): when the Zeiten app has taken the data over and confirmed,
 * Kontor keeps its copy read-only (Claas: delete only later, with the user's OK) and points to the Zeiten app.
 */
object ZeitenMoved {
    private const val PREFS = "verbund"
    private const val KEY = "zeiten_moved_at"
    private val state = MutableStateFlow<Long?>(null)

    fun movedAt(context: Context): Long =
        state.value ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, 0L).also { state.value = it }

    fun flow(context: Context): StateFlow<Long?> { movedAt(context); return state }

    fun confirm(context: Context, at: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY, at).apply()
        state.value = at
    }

    /** Extras the Zeiten app reads on start: make (or open) the project for this offer / order there. */
    const val EXTRA_OFFER_ID = "de.chc.zeiten.extra.OFFER_ID"
    const val EXTRA_ORDER_ID = "de.chc.zeiten.extra.ORDER_ID"

    /** After the move: opens the Zeiten app (optionally on the project of an offer/order) and returns true; false if nothing moved or the app is not there. */
    fun openZeitenApp(context: Context, offerId: Long? = null, orderId: Long? = null): Boolean {
        if (movedAt(context) == 0L) return false
        val pkg = Verbund.findSibling(context, Verbund.ZEITEN_PACKAGES) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        offerId?.let { launch.putExtra(EXTRA_OFFER_ID, it) }
        orderId?.let { launch.putExtra(EXTRA_ORDER_ID, it) }
        return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    /** Test hook. */
    fun reset(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply(); state.value = 0L }

    /** Shown at the top of Kontor's Zeiten area once the data lives in the Zeiten app (screens are read-only then). */
    @Composable
    fun Notice() {
        val context = LocalContext.current
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Zeiten und Projekte liegen jetzt in der App Zeiten & Projekte", fontWeight = FontWeight.Bold)
                Text(
                    "Hier sehen Sie noch den Stand von der Übernahme. Neue Projekte und Stunden erfassen Sie in Zeiten & Projekte.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (Verbund.findSibling(context, Verbund.ZEITEN_PACKAGES) != null) Button(onClick = { openZeitenApp(context) }) { Text("Zeiten & Projekte öffnen") }
            }
        }
    }
}
