package de.chc.belege

import de.chc.rechnung.ui.theme.installKontorSplash
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.chc.rechnung.ui.components.absence
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.ui.theme.LocalDarkTheme
import de.chc.rechnung.ui.theme.RechnungTheme

/**
 * Belege & Ausgaben as its own app, step 1: the same screens as in Kontor (overview with receipts and bank
 * statements, receipt editor, statement editor), on the app's own database. Three screens only, so a small
 * saveable state instead of a navigation graph.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installKontorSplash(savedInstanceState) // start screen like Kontor (M #40)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startNew = intent?.getStringExtra(de.chc.verbund.Verbund.EXTRA_START) == de.chc.verbund.Verbund.START_NEW
        setContent { RechnungTheme { BelegeAppRoot(onExit = { finish() }, startNew = startNew) } }
    }
}

/** Which screen is open: overview, or the editor of one receipt / statement (id 0 = new). */
private enum class Page { OVERVIEW, EXPENSE, STATEMENT }

@Composable
fun BelegeAppRoot(onExit: () -> Unit, startNew: Boolean = false) = DarkBackground { BelegeAppPages(onExit, startNew) }

/**
 * The window behind the app is always light, whatever the look chosen in Kontor. In dark mode this paints everything
 * that no page covers (beside or below a page, around a notice). Light mode keeps the window as it is.
 */
@Composable
private fun DarkBackground(content: @Composable () -> Unit) {
    val dark = LocalDarkTheme.current
    Surface(
        Modifier.fillMaxSize(),
        color = if (dark) MaterialTheme.colorScheme.background else Color.Transparent,
        contentColor = if (dark) MaterialTheme.colorScheme.onBackground else LocalContentColor.current,
        content = content,
    )
}

@Composable
private fun BelegeAppPages(onExit: () -> Unit, startNew: Boolean) {
    // Kontor present? Checked again whenever the app comes to the front (the user may just have installed it).
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var kontor by rememberSaveable { mutableStateOf<de.chc.verbund.KontorConnection.State?>(null) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(lifecycle, retries) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val before = kontor
            kontor = withContext(Dispatchers.IO) { KontorStatus.probe(context) }
            // Back after Kontor was installed or updated: what was read without it is read again, no old notice stays.
            if (before != null && before != de.chc.verbund.KontorConnection.State.CONNECTED && kontor == de.chc.verbund.KontorConnection.State.CONNECTED) de.chc.verbund.KontorConnection.retry()
        }
    }
    // 763: the data lives in Kontor. Receipts still in this app's old database go back first (read-only until then).
    var pending by remember { mutableStateOf<de.chc.rechnung.belege.BelegeTransfer.Summary?>(null) }
    var refresh by remember { mutableStateOf(0) }
    // Step 5: the Kleinunternehmer flag is Kontor's; the local copy only bridges the time Kontor is not reachable.
    // M #37: the look (style, dark mode, font) too; without Kontor the defaults (Nordlicht II). „Other version“ keeps the last copy.
    LaunchedEffect(kontor) {
        val settings = (context.applicationContext as de.chc.rechnung.RechnungApp).settingsRepository
        withContext(Dispatchers.IO) {
            when (kontor) {
                de.chc.verbund.KontorConnection.State.CONNECTED -> {
                    de.chc.rechnung.domain.KontorLink.kleinunternehmer(context)?.let { settings.setKleinunternehmer(it) }
                    de.chc.rechnung.domain.KontorLink.look(context)?.forEach { (k, v) -> settings.setUiChoice(k, v) }
                }
                de.chc.verbund.KontorConnection.State.MISSING -> de.chc.rechnung.belege.KontorLookContract.CHOICES.forEach { (k, v) -> settings.setUiChoice(k, v) }
                else -> Unit
            }
        }
    }
    val handedBack by KontorHandback.finished.collectAsState()
    LaunchedEffect(kontor, refresh, handedBack) {
        pending = if (kontor == de.chc.verbund.KontorConnection.State.CONNECTED) withContext(Dispatchers.IO) { runCatching { KontorHandback.pending(context) }.getOrNull() } else null
    }
    // The overview says itself why Kontor is not there; the card below stays away then, so there are not two.
    var saidAbove by remember { mutableStateOf(false) }
    val notice: (@Composable () -> Unit)? = when {
        kontor == null -> null
        kontor != de.chc.verbund.KontorConnection.State.CONNECTED -> { {
            androidx.compose.runtime.DisposableEffect(Unit) { saidAbove = true; onDispose { saidAbove = false } }
            KontorNotice(kontor!!)
        } }
        pending != null -> { { HandbackCard(pending!!) { refresh++ } } }
        else -> null
    }
    CompositionLocalProvider(
        BelegeEntry.LocalReadOnlyNotice provides notice,
        BelegeEntry.LocalOverviewFooter provides { PracticeFooter() }
    ) { de.chc.rechnung.ui.components.WithKontorRetry("Belege & Ausgaben", show = !saidAbove, absence = kontor?.absence(),
        onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) }) { BelegeScreens(onExit, startNew) } }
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
    var problem by remember { mutableStateOf<String?>(null) }
    var tries by remember { mutableStateOf(0) }
    var licenses by remember { mutableStateOf(false) }
    LaunchedEffect(done, tries) { count = de.chc.rechnung.belege.BelegeExportSource.countPracticeReceipts(app) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        done?.let { n -> de.chc.rechnung.ui.components.InfoNote(if (n == 1) "1 Übungsbeleg gelöscht." else "$n Übungsbelege gelöscht.") }
        problem?.let { de.chc.rechnung.ui.components.InfoNote(it) }
        if (count > 0) androidx.compose.material3.OutlinedButton(onClick = { ask = true }) {
            Text(if (count == 1) "1 Übungsbeleg löschen" else "$count Übungsbelege löschen")
        }
        androidx.compose.material3.TextButton(onClick = { licenses = true }) { Text("Open-Source-Lizenzen") }
    }
    if (licenses) LicensesDialog(onClose = { licenses = false })
    if (ask) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Übungsbelege löschen?",
        confirmLabel = "Übungsbelege löschen",
        onConfirm = { ask = false; scope.launch {
            problem = null
            // Kontor may stop answering in between: some may be gone already, so the number on the button is read again.
            try { done = de.chc.rechnung.belege.BelegeExportSource.deletePracticeReceipts(app) } catch (c: kotlinx.coroutines.CancellationException) { throw c }
            catch (_: Exception) { done = null; tries++; problem = "Nicht alle Übungsbelege konnten gelöscht werden. Bitte versuchen Sie es noch einmal." }
        } },
        onDismiss = { ask = false }
    ) {
        Text("Gelöscht werden nur Belege, deren Lieferant mit „TEST“ beginnt, mit ihren Fotos. Alle anderen Belege bleiben. " +
            "Dieser Vorgang lässt sich nicht rückgängig machen.")
    }
}

/** Calm hint while Kontor is missing: the shared notice of all extra apps (storyboard proposal 3). */
@Composable
private fun KontorNotice(state: de.chc.verbund.KontorConnection.State) {
    val context = LocalContext.current
    de.chc.rechnung.ui.components.KontorNoticeCard(
        appName = "Belege & Ausgaben",
        absence = state.absence() ?: de.chc.rechnung.ui.components.KontorAbsence.SILENT,
        onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) },
        // Only an older Kontor still shows the data; it lives there (763).
        stillPossible = if (state != de.chc.verbund.KontorConnection.State.TOO_OLD) null else "Bis dahin können Sie Ihre Belege und Kontoauszüge ansehen, aber keine neuen erfassen.",
    )
}

/** „Daten an Kontor zurückgeben“ (M #55.2): receipts from the app's old own database go to Kontor, checked, then removed here. */
@Composable
private fun HandbackCard(pending: de.chc.rechnung.belege.BelegeTransfer.Summary, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val receipts = if (pending.receipts == 1) "1 Beleg" else "${pending.receipts} Belege"
    val statements = if (pending.statements == 1) "1 Kontoauszug" else "${pending.statements} Kontoauszüge"
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Daten an Kontor zurückgeben", fontWeight = FontWeight.Bold)
            Text(
                "Belege & Ausgaben speichert jetzt alles in Kontor – so ist alles in einer Datensicherung. In dieser App liegen noch " +
                    "$receipts und $statements. Geben Sie alles an Kontor zurück; danach erfassen Sie wie gewohnt hier.",
                style = MaterialTheme.typography.bodyMedium
            )
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Button(enabled = !busy, onClick = {
                busy = true; problem = null
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { KontorHandback.run(context) } }
                    busy = false
                    r.onSuccess { onDone() }.onFailure {
                        problem = if (it is KontorHandback.Mismatch || it is KontorRefused) it.message
                        else "Das Zurückgeben hat nicht geklappt. Hier ist nichts gelöscht – bitte versuchen Sie es noch einmal."
                    }
                }
            }) { Text(if (busy) "Wird zurückgegeben …" else "Jetzt an Kontor zurückgeben") }
        }
    }
}

@Composable
private fun BelegeScreens(onExit: () -> Unit, startNew: Boolean = false) {
    // Kontor's „Beleg erfassen“ (storyboard proposal 1): straight into a new receipt; Back from it returns to Kontor.
    var page by rememberSaveable { mutableStateOf(if (startNew) Page.EXPENSE else Page.OVERVIEW) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var statementsTab by rememberSaveable { mutableStateOf(false) }
    var fromKontor by rememberSaveable { mutableStateOf(startNew) }
    val back = { if (fromKontor) { fromKontor = false; onExit() } else page = Page.OVERVIEW }
    // Typed input survives rotation and, from disk, the app being ended – the same way as in Kontor.
    val app = LocalContext.current.applicationContext as de.chc.rechnung.RechnungApp
    val draftKey = when (page) { Page.EXPENSE -> "expense:$id"; Page.STATEMENT -> "statement:$id"; else -> null }
    de.chc.rechnung.ui.components.ForgetClosedDrafts(listOfNotNull(draftKey))
    when (page) {
        // 773 (A3): input that still waits to be saved is listed on the start page.
        Page.OVERVIEW -> androidx.compose.runtime.CompositionLocalProvider(de.chc.rechnung.ui.components.LocalStartGroup provides {
            val waiting = de.chc.rechnung.ui.components.rememberWaiting(setOf("expense")) { slot ->
                if (slot.recordId != 0L && !BelegeEntry.receiptExists(app, slot.recordId)) null
                else de.chc.rechnung.ui.components.Unfinished.value(slot, "supplier") as? String ?: ""
            }
            de.chc.rechnung.ui.components.WaitingGroup(waiting.orEmpty()) { id = it.recordId; statementsTab = false; fromKontor = false; page = Page.EXPENSE }
        }) {
            BelegeEntry.Overview(
                onBack = onExit,
                onOpenExpense = { id = it; statementsTab = false; fromKontor = false; page = Page.EXPENSE },
                onOpenStatement = { id = it; statementsTab = true; page = Page.STATEMENT },
                statementsTab = statementsTab
            )
        }
        Page.EXPENSE -> androidx.compose.runtime.key(draftKey) {
            BackHandler(onBack = back)
            de.chc.rechnung.ui.components.DraftScope(persistAs = "expense", recordId = id, onBack = back, storeKey = draftKey,
                sameRecord = { rid, loaded -> BelegeEntry.sameReceipt(app, rid, loaded) }) { BelegeEntry.ExpenseEditor(id, onDone = back) }
        }
        Page.STATEMENT -> androidx.compose.runtime.key(draftKey) {
            BackHandler(onBack = back)
            de.chc.rechnung.ui.components.DraftScope(onBack = back, storeKey = draftKey) { BelegeEntry.StatementEditor(id, onDone = back) }
        }
    }
}

/** Licences of everything shipped in the Belege app (PdfBox, AndroidX, the shared fonts) – assets/licenses/NOTICE.txt. */
@Composable
private fun LicensesDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val text = remember { runCatching { context.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Scaffold(topBar = {
            de.chc.rechnung.ui.components.TopAppBar(
                title = { Text("Open-Source-Lizenzen") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        }) { pad ->
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(text, Modifier.padding(pad).fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
        }
    }
}
