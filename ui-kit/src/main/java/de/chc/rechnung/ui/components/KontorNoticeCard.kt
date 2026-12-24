package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.chc.verbund.KontorConnection

/** Why Kontor can't be used: not installed, another edition (other key), too old, or no answer right now (770). */
enum class KontorAbsence { MISSING, NOT_ANSWERING, TOO_OLD, SILENT }

/** The notice for a connection state; null = connected, no notice. */
fun KontorConnection.State.absence(): KontorAbsence? = when (this) {
    KontorConnection.State.CONNECTED -> null
    KontorConnection.State.MISSING -> KontorAbsence.MISSING
    KontorConnection.State.OTHER_KEY -> KontorAbsence.NOT_ANSWERING
    KontorConnection.State.TOO_OLD -> KontorAbsence.TOO_OLD
    KontorConnection.State.SILENT -> KontorAbsence.SILENT
}

/**
 * The one "ohne Kontor" notice shared by all extra apps (navigation storyboard, proposal 3, Claas 19.12.2026):
 * same card, same wording, same button everywhere. [title] and [missingText] default to the wording for apps that keep
 * their data in Kontor; the Scanner (works alone) passes its own, naming only what is missing. [stillPossible] adds
 * what still works until Kontor is there (e.g. "Bis dahin können Sie Ihre Belege ansehen …").
 */
@Composable
fun KontorNoticeCard(
    appName: String,
    absence: KontorAbsence,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    title: String = "$appName arbeitet zusammen mit Kontor",
    missingText: String = "$appName speichert alles in Kontor – so ist alles in einer Datensicherung. Bitte installieren Sie Kontor.",
    stillPossible: String? = null,
    onRetry: () -> Unit = KontorConnection::retry,
) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (absence == KontorAbsence.SILENT) "Kontor hat gerade nicht geantwortet" else title, fontWeight = FontWeight.Bold)
            val body = when (absence) {
                KontorAbsence.MISSING -> missingText
                KontorAbsence.NOT_ANSWERING -> "Kontor ist installiert, antwortet aber nicht – vielleicht eine ältere oder eine andere " +
                    "Ausgabe (z. B. eine Testversion). Bitte aktualisieren Sie Kontor oder installieren Sie beide Apps aus derselben Quelle."
                KontorAbsence.TOO_OLD -> "Kontor auf diesem Gerät ist älter als diese App. Bitte aktualisieren Sie Kontor – danach geht es hier weiter. Ihre Daten bleiben erhalten."
                KontorAbsence.SILENT -> "Deshalb fehlt hier vielleicht etwas – gelöscht ist nichts. Bitte versuchen Sie es noch einmal. Hilft das nicht, öffnen Sie Kontor einmal selbst."
            }
            Text(listOfNotNull(body, stillPossible).joinToString(" "), style = MaterialTheme.typography.bodyMedium)
            if (absence == KontorAbsence.SILENT) Button(onClick = onRetry) { Text("Noch einmal versuchen") }
            else Button(onClick = onInstall) {
                Text(if (absence == KontorAbsence.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        }
    }
}

/**
 * [content] with the calm notice below it while a read got no answer (770): what is on screen may be incomplete, and
 * „Noch einmal versuchen“ reads it again. Nothing typed is lost. [show] false: the app already says above why Kontor
 * is not there; [content] stays where it is either way. Hidden while the keyboard is open: the card below would leave
 * no room to type (with large text none at all); it is back when the keyboard closes. [absence]: what the app knows
 * about Kontor; when it is missing or too old the card says that (with [onInstall]), not „nicht geantwortet“.
 */
@Composable
fun WithKontorRetry(appName: String, show: Boolean = true, absence: KontorAbsence? = null, onInstall: () -> Unit = {}, content: @Composable () -> Unit) {
    val failed by KontorConnection.readFailed.collectAsState()
    val keyboard = keyboardOpen()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { content() }
        if (failed && show && !keyboard) KontorNoticeCard(appName, absence ?: KontorAbsence.SILENT, onInstall = onInstall,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp))
    }
}

/**
 * Is the keyboard up? Two ways, since Android differs: from 15 on the window keeps its size and the keyboard is an inset;
 * before, the window shrinks and that inset may not arrive here, so the root window is asked after each layout.
 * (Not `isImeVisible`: that answers „yes“ until the first insets arrive.)
 */
@Composable
private fun keyboardOpen(): Boolean {
    val view = LocalView.current
    var atRoot by remember { mutableStateOf(false) }
    DisposableEffect(view) {
        val look = android.view.ViewTreeObserver.OnGlobalLayoutListener {
            atRoot = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(look)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(look) }
    }
    val inset = WindowInsets.ime.getBottom(LocalDensity.current)
    return atRoot || inset > 0
}
