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
 * Kontor's side of the Belege move (design §8, Z 18.12.2026): when the Belege app has taken the data over and confirmed,
 * Kontor keeps its copy read-only (Claas: delete only later, with the user's OK) and points to the Belege app.
 */
object BelegeMoved {
    private const val PREFS = "verbund"
    private const val KEY = "belege_moved_at"
    private val state = MutableStateFlow<Long?>(null)

    fun movedAt(context: Context): Long =
        state.value ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, 0L).also { state.value = it }

    fun flow(context: Context): StateFlow<Long?> { movedAt(context); return state }

    fun confirm(context: Context, at: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY, at).apply()
        state.value = at
    }

    /** After the move: opens the Belege app and returns true; false if nothing moved or the app is not there. */
    fun openBelegeApp(context: Context): Boolean {
        if (movedAt(context) == 0L) return false
        val pkg = Verbund.findSibling(context, Verbund.BELEGE_PACKAGES) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    /** Test hook. */
    fun reset(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply(); state.value = 0L }

    /** Shown at the top of Kontor's Belege area once the data lives in the Belege app (screens are read-only then). */
    @Composable
    fun Notice() {
        val context = LocalContext.current
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Belege liegen jetzt in der App Belege & Ausgaben", fontWeight = FontWeight.Bold)
                Text(
                    "Hier sehen Sie noch den Stand von der Übernahme. Neue Belege und Kontoauszüge erfassen Sie in Belege & Ausgaben.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (Verbund.findSibling(context, Verbund.BELEGE_PACKAGES) != null) Button(onClick = { openBelegeApp(context) }) { Text("Belege & Ausgaben öffnen") }
            }
        }
    }
}
