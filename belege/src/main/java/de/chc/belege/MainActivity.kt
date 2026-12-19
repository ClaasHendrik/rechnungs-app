package de.chc.belege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.ui.theme.RechnungTheme

/**
 * Belege & Ausgaben as its own app, step 1: the same screens as in Kontor (overview with receipts and bank
 * statements, receipt editor, statement editor), on the app's own database. Three screens only, so a small
 * saveable state instead of a navigation graph.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RechnungTheme { BelegeAppRoot(onExit = { finish() }) } }
    }
}

/** Which screen is open: overview, or the editor of one receipt / statement (id 0 = new). */
private enum class Page { OVERVIEW, EXPENSE, STATEMENT }

@Composable
fun BelegeAppRoot(onExit: () -> Unit) {
    // Kontor present? Checked again whenever the app comes to the front (the user may just have installed it).
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var kontor by rememberSaveable { mutableStateOf<KontorStatus.State?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            kontor = withContext(Dispatchers.IO) { KontorStatus.probe(context) }
        }
    }
    // Connected: does Kontor still hold Belege that are not here yet? (design §8; checked with the Kontor state)
    var offer by remember { mutableStateOf<KontorHandover.Offer>(KontorHandover.Offer.None) }
    var refresh by remember { mutableStateOf(0) }
    // Step 5: the Kleinunternehmer flag is Kontor's; the local copy only bridges the time Kontor is not reachable.
    // M #37: the look (style, dark mode, font) too; without Kontor the defaults (Nordlicht II). „Other version“ keeps the last copy.
    LaunchedEffect(kontor) {
        val settings = (context.applicationContext as de.chc.rechnung.RechnungApp).settingsRepository
        withContext(Dispatchers.IO) {
            when (kontor) {
                KontorStatus.State.CONNECTED -> {
                    de.chc.rechnung.domain.KontorLink.kleinunternehmer(context)?.let { settings.setKleinunternehmer(it) }
                    de.chc.rechnung.domain.KontorLink.look(context)?.forEach { (k, v) -> settings.setUiChoice(k, v) }
                }
                KontorStatus.State.MISSING -> de.chc.rechnung.belege.KontorLookContract.CHOICES.forEach { (k, v) -> settings.setUiChoice(k, v) }
                else -> Unit
            }
        }
    }
    LaunchedEffect(kontor, refresh) {
        offer = if (kontor == KontorStatus.State.CONNECTED) withContext(Dispatchers.IO) { runCatching { KontorHandover.offer(context) }.getOrDefault(KontorHandover.Offer.None) }
        else KontorHandover.Offer.None
    }
    val notice: (@Composable () -> Unit)? = when {
        kontor == null -> null
        kontor != KontorStatus.State.CONNECTED -> { { KontorNotice(kontor!!) } }
        offer !is KontorHandover.Offer.None -> { { HandoverCard(offer) { refresh++ } } }
        else -> null
    }
    CompositionLocalProvider(
        BelegeEntry.LocalReadOnlyNotice provides notice,
        BelegeEntry.LocalOverviewFooter provides { PracticeFooter() }
    ) { BelegeScreens(onExit) }
}

/**
 * „Übungsbelege löschen“ (M #36): the same clean-up Kontor's „Übungsdaten löschen“ does for receipts, for when Kontor
 * is missing or the user is only in this app. Only receipts whose supplier starts with „TEST“; shown only when there are some.
 */
@Composable
private fun PracticeFooter() {
    val app = LocalContext.current.applicationContext as de.chc.rechnung.RechnungApp
    val scope = rememberCoroutineScope()
    var count by remember { mutableStateOf(0) }
    var ask by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Int?>(null) }
    var licenses by remember { mutableStateOf(false) }
    LaunchedEffect(done) { count = de.chc.rechnung.belege.BelegeExportSource.countPracticeReceipts(app) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        done?.let { n -> de.chc.rechnung.ui.components.InfoNote(if (n == 1) "1 Übungsbeleg gelöscht." else "$n Übungsbelege gelöscht.") }
        if (count > 0) androidx.compose.material3.OutlinedButton(onClick = { ask = true }) {
            Text(if (count == 1) "1 Übungsbeleg löschen" else "$count Übungsbelege löschen")
        }
        androidx.compose.material3.TextButton(onClick = { licenses = true }) { Text("Open-Source-Lizenzen") }
    }
    if (licenses) LicensesDialog(onClose = { licenses = false })
    if (ask) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Übungsbelege löschen?",
        confirmLabel = "Übungsbelege löschen",
        onConfirm = { ask = false; scope.launch { done = de.chc.rechnung.belege.BelegeExportSource.deletePracticeReceipts(app) } },
        onDismiss = { ask = false }
    ) {
        Text("Gelöscht werden nur Belege, deren Lieferant mit „TEST“ beginnt, mit ihren Fotos. Alle anderen Belege bleiben. " +
            "Das lässt sich nicht rückgängig machen.")
    }
}

/** Calm hint while Kontor is missing (Claas 18.12.: read-only + „Kontor installieren“). */
@Composable
private fun KontorNotice(state: KontorStatus.State) {
    val context = LocalContext.current
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Belege & Ausgaben arbeitet zusammen mit Kontor", fontWeight = FontWeight.Bold)
            Text(
                if (state == KontorStatus.State.MISSING)
                    "Bitte installieren Sie Kontor. Bis dahin können Sie Ihre Belege und Kontoauszüge ansehen, aber keine neuen erfassen."
                else
                    "Kontor ist installiert, antwortet aber nicht. Bitte aktualisieren Sie Kontor. Bis dahin können Sie Ihre Belege ansehen.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { KontorStatus.openPlayPage(context) }) {
                Text(if (state == KontorStatus.State.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        }
    }
}

/** Take-over of the Belege from Kontor. New entries wait until it is done, so ids can stay the same in both apps. */
@Composable
private fun HandoverCard(offer: KontorHandover.Offer, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (offer) {
                is KontorHandover.Offer.Take -> {
                    val k = offer.info.kontor
                    Text("Belege aus Kontor übernehmen", fontWeight = FontWeight.Bold)
                    Text(
                        "In Kontor liegen ${k.receipts} Belege und ${k.statements} Kontoauszüge. Übernehmen Sie sie hierher – Kontor " +
                            "behält eine Kopie zum Ansehen. Neue Belege erfassen Sie nach der Übernahme hier.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    Button(enabled = !busy, onClick = {
                        busy = true; problem = null
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { runCatching { KontorHandover.take(context, offer.info) } }
                            busy = false
                            r.onSuccess { onDone() }.onFailure {
                                problem = if (it is de.chc.rechnung.belege.BelegeTransfer.Mismatch)
                                    "Die Übernahme war nicht vollständig. In Kontor ist nichts verändert – bitte versuchen Sie es noch einmal."
                                else "Übernahme nicht möglich: ${it.message ?: "unbekannter Fehler"}. In Kontor ist nichts verändert."
                            }
                        }
                    }) { Text(if (busy) "Wird übernommen …" else "Jetzt übernehmen") }
                }
                is KontorHandover.Offer.Both -> {
                    Text("In Kontor liegen noch Belege", fontWeight = FontWeight.Bold)
                    Text(
                        "Kontor enthält noch ${offer.info.kontor.receipts} Belege, und hier gibt es schon eigene. Zusammenführen geht " +
                            "noch nicht automatisch. Bis dahin bleiben beide Stände erhalten; hier können Sie nur ansehen.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                KontorHandover.Offer.None -> {}
            }
        }
    }
}

@Composable
private fun BelegeScreens(onExit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var statementsTab by rememberSaveable { mutableStateOf(false) }
    val back = { page = Page.OVERVIEW }
    when (page) {
        Page.OVERVIEW -> BelegeEntry.Overview(
            onBack = onExit,
            onOpenExpense = { id = it; statementsTab = false; page = Page.EXPENSE },
            onOpenStatement = { id = it; statementsTab = true; page = Page.STATEMENT },
            statementsTab = statementsTab
        )
        Page.EXPENSE -> { BackHandler(onBack = back); BelegeEntry.ExpenseEditor(id, onDone = back) }
        Page.STATEMENT -> { BackHandler(onBack = back); BelegeEntry.StatementEditor(id, onDone = back) }
    }
}

/** Licences of everything shipped in the Belege app (PdfBox, AndroidX, the shared fonts) – assets/licenses/NOTICE.txt. */
@Composable
private fun LicensesDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val text = remember { runCatching { context.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                    Text("Open-Source-Lizenzen", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                }
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(text, Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
