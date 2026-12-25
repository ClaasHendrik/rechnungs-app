package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.chc.verbund.KontorConnection
import kotlin.math.roundToInt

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
 * what still works until Kontor is there (e.g. "Bis dahin können Sie Ihre Belege ansehen …"). [largestShare] of the
 * height it is in is the most it takes ([NOTICE_SHARE] beside a page); a longer text scrolls, the button stays in view.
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
    largestShare: Float = 1f,
) {
    Card(Modifier.atMost(largestShare).then(modifier)) {
        TextAboveButton(Modifier.padding(16.dp), text = {
            Text(if (absence == KontorAbsence.SILENT) "Kontor hat gerade nicht geantwortet" else title, fontWeight = FontWeight.Bold)
            val body = when (absence) {
                KontorAbsence.MISSING -> missingText
                KontorAbsence.NOT_ANSWERING -> "Kontor ist installiert, antwortet aber nicht – vielleicht eine ältere oder eine andere " +
                    "Ausgabe (z. B. eine Testversion). Bitte aktualisieren Sie Kontor oder installieren Sie beide Apps aus derselben Quelle."
                KontorAbsence.TOO_OLD -> "Kontor auf diesem Gerät ist älter als diese App. Bitte aktualisieren Sie Kontor – danach geht es hier weiter. Ihre Daten bleiben erhalten."
                KontorAbsence.SILENT -> "Deshalb fehlt hier vielleicht etwas – gelöscht ist nichts. Bitte versuchen Sie es noch einmal. Hilft das nicht, öffnen Sie Kontor einmal selbst."
            }
            Text(listOfNotNull(body, stillPossible).joinToString(" "), style = MaterialTheme.typography.bodyMedium)
        }, button = {
            if (absence == KontorAbsence.SILENT) Button(onClick = onRetry) { Text("Noch einmal versuchen") }
            else Button(onClick = onInstall) {
                Text(if (absence == KontorAbsence.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        })
    }
}

/** The most of the height a notice takes beside a page (look finding 13): the page keeps the other half. */
const val NOTICE_SHARE = 0.5f

/** Also on a phone held sideways, where the notice scrolls at the normal text size already. false = only upright. */
private const val SHARE_SIDEWAYS = true

@Composable
private fun Modifier.atMost(share: Float): Modifier {
    val screen = LocalConfiguration.current
    val sideways = screen.screenHeightDp < 480 && screen.screenWidthDp > screen.screenHeightDp
    if (share >= 1f || (sideways && !SHARE_SIDEWAYS)) return this
    return layout { measurable, constraints ->
        val most = if (constraints.hasBoundedHeight) (constraints.maxHeight * share).roundToInt().coerceAtLeast(constraints.minHeight) else constraints.maxHeight
        val card = measurable.measure(constraints.copy(maxHeight = most))
        layout(card.width, card.height) { card.place(0, 0) }
    }
}

/** [button] gets its height first, [text] what is left, and scrolls if that is not enough. */
@Composable
private fun TextAboveButton(modifier: Modifier, text: @Composable ColumnScope.() -> Unit, button: @Composable () -> Unit) {
    Layout({
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = text)
        Box { button() }
    }, modifier) { (words, answer), constraints ->
        val gap = 8.dp.roundToPx()
        val below = answer.measure(constraints.copy(minWidth = 0, minHeight = 0))
        // A page that scrolls itself gives no height: then the text takes what it needs.
        val room = if (constraints.hasBoundedHeight) (constraints.maxHeight - below.height - gap).coerceAtLeast(0)
            else words.maxIntrinsicHeight(constraints.maxWidth)
        val above = words.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = room))
        layout(maxOf(above.width, below.width, constraints.minWidth), (above.height + gap + below.height).coerceIn(constraints.minHeight, constraints.maxHeight)) {
            above.place(0, 0); below.place(0, above.height + gap)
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
        if (failed && show && !keyboard) KontorNoticeCard(appName, absence ?: KontorAbsence.SILENT, onInstall = onInstall, largestShare = NOTICE_SHARE,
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
