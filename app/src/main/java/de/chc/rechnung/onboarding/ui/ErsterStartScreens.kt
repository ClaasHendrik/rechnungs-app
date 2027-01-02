package de.chc.rechnung.onboarding.ui

import de.chc.rechnung.ui.go
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import de.chc.rechnung.R
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.onboarding.ErsterStart
import de.chc.rechnung.onboarding.ErsterStartTexte as T
import de.chc.rechnung.pakete.ui.PaketEinrichtungScreen
import de.chc.rechnung.pakete.ui.PaketWahlScreen
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.CannotBeUndone
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.LoudConfirmDialog
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.navigation.Screen
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import de.chc.rechnung.ui.components.Card

/**
 * Called first thing in RechnungAppRoot: on a fresh install the full-screen first start (welcome → package →
 * walkthrough) is shown instead of the app; afterwards the app opens on the training page. Returns true while the
 * first start (or the check for it) covers the screen.
 */
@Composable
fun ErsterStartGate(navController: NavHostController): Boolean {
    val app = rechnungApp()
    var run by remember { mutableStateOf<Boolean?>(null) }
    var next by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { run = ErsterStart.shouldRun(app) }
    // Navigate only once the app's NavHost has its graph.
    LaunchedEffect(next, run) {
        val route = next ?: return@LaunchedEffect
        if (run != false) return@LaunchedEffect
        navController.currentBackStackEntryFlow.first()
        next = null
        navController.go(route)
    }
    return when (run) {
        null -> { Box(Modifier.fillMaxSize()); true }
        true -> {
            val scope = rememberCoroutineScope()
            ErsterStartFlow(onFinished = { route ->
                scope.launch { ErsterStart.finish(app); next = route; run = false }
            })
            true
        }
        false -> false
    }
}

private enum class Schritt { WILLKOMMEN, PAKET, PAKET_SETUP, RUNDGANG }

/** The full-screen part (no menu bar): every step has „Überspringen“ or a way back (ui-rules, first-run exception). */
@Composable
fun ErsterStartFlow(onFinished: (String?) -> Unit) {
    var step by rememberSaveable { mutableStateOf(Schritt.WILLKOMMEN) }
    var paketId by rememberSaveable { mutableStateOf<String?>(null) }
    // 768 (Claas): during the first start the phone's back button / gesture stays inside the flow – one step back,
    // never out of the app or past the walkthrough. On the welcome page it does nothing.
    androidx.activity.compose.BackHandler {
        step = when (step) {
            Schritt.WILLKOMMEN -> Schritt.WILLKOMMEN
            Schritt.PAKET -> Schritt.WILLKOMMEN
            Schritt.PAKET_SETUP -> Schritt.PAKET
            Schritt.RUNDGANG -> if (paketId != null) Schritt.PAKET_SETUP else Schritt.PAKET
        }
    }
    when (step) {
        Schritt.WILLKOMMEN -> Willkommen(onStart = { step = Schritt.PAKET }, onSkip = { onFinished(null) },
            onRestore = { onFinished(Screen.Backup.route) })
        Schritt.PAKET -> PaketWahlScreen(
            onBack = { step = Schritt.WILLKOMMEN },
            onChoose = { id -> paketId = id; step = Schritt.PAKET_SETUP },
            onSkip = { step = Schritt.RUNDGANG },
            skipLabel = T.OHNE_PAKET
        )
        Schritt.PAKET_SETUP -> PaketEinrichtungScreen(
            packageId = paketId.orEmpty(),
            onBack = { step = Schritt.PAKET },
            onDone = { step = Schritt.RUNDGANG }
        )
        Schritt.RUNDGANG -> {
            val app = rechnungApp()
            val points by produceState(T.RUNDGANG) { value = ErsterStart.rundgang(app) }
            Surface(Modifier.fillMaxSize()) {
                RundgangPager(points, closeLabel = "Überspringen", onClose = { onFinished(Screen.Training.route) },
                    finishLabel = "Weiter zum Üben", onFinish = { onFinished(Screen.Training.route) }, onOpen = null)
            }
        }
    }
}

@Composable
private fun Willkommen(onStart: () -> Unit, onSkip: () -> Unit, onRestore: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                androidx.compose.foundation.Image(painter = androidx.compose.ui.res.painterResource(R.drawable.kontor_lockup),
                    contentDescription = "Kontor", modifier = Modifier.height(64.dp))
                Text(T.WILLKOMMEN_TITEL, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(T.WILLKOMMEN_TEXT, style = MaterialTheme.typography.bodyLarge)
                T.WILLKOMMEN_SCHRITTE.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text("${i + 1}.", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                        Text(s, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(T.WILLKOMMEN_HINWEIS, style = MaterialTheme.typography.bodySmall)
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.LOS) }
                OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.WIEDERHERSTELLEN) }
                TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.UEBERSPRINGEN_ALLES) }
            }
        }
    }
}

private fun iconFor(id: String): ImageVector = when (id) {
    "start" -> Icons.Filled.Home
    "kunden" -> Icons.Filled.People
    "angebot" -> Icons.Filled.Description
    "rechnung" -> Icons.Filled.ReceiptLong
    "senden" -> Icons.Filled.Send
    "zahlungen" -> Icons.Filled.Euro
    else -> Icons.Filled.Backup
}

/**
 * The seven points one at a time. [onOpen] (inside the app only) adds „Seite öffnen“; in the full-screen first
 * start there is no app behind it yet, so the point only names the page.
 */
@Composable
fun RundgangPager(
    points: List<T.Punkt>, closeLabel: String, onClose: () -> Unit, finishLabel: String, onFinish: () -> Unit,
    onOpen: ((String) -> Unit)?
) {
    var i by rememberSaveable { mutableIntStateOf(0) }
    val p = points[i.coerceIn(0, points.lastIndex)]
    // 768: back goes to the previous point first (registered after the flow's handler, so it wins while i > 0).
    androidx.activity.compose.BackHandler(enabled = i > 0) { i-- }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${T.RUNDGANG_TITEL} · ${i + 1} von ${points.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text(closeLabel) }
            }
            LinearProgressIndicator(progress = { (i + 1f) / points.size }, modifier = Modifier.fillMaxWidth())
            Icon(iconFor(p.id), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            Text(p.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(p.text, style = MaterialTheme.typography.bodyLarge)
            Text("Zu finden auf der Seite „${p.screen}“.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onOpen != null) OutlinedButton(onClick = { onOpen(p.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Seite „${p.screen}“ öffnen") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (i > 0) OutlinedButton(onClick = { i-- }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Zurück") }
                else Spacer(Modifier.weight(1f))
                if (i < points.lastIndex) Button(onClick = { i++ }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Weiter") }
                else Button(onClick = onFinish, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(finishLabel) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(title: String, onBack: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } })
    }) { padding ->
        Column((if (scroll) Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)
            else Modifier.fillMaxSize().padding(padding)),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** Walkthrough inside the app (from „Erste Schritte“): the same points, each with „Seite öffnen“. */
@Composable
fun RundgangScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val app = rechnungApp()
    val points by produceState(T.RUNDGANG) { value = ErsterStart.rundgang(app) }
    Page(T.RUNDGANG_TITEL, onBack, scroll = false) {
        RundgangPager(points, closeLabel = "Schließen", onClose = onBack, finishLabel = "Fertig", onFinish = onBack, onOpen = onOpen)
    }
}

@Composable
private fun Status(done: Boolean?, label: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(if (done == true) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, contentDescription = null,
            tint = if (done == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label ?: if (done == true) T.ERLEDIGT else T.OFFEN, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Step(title: String, text: String, status: @Composable () -> Unit, actions: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            status()
            Text(text, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

/** Training (S4 step 3): practice data of the package and three tasks that tick themselves off. */
@Composable
fun TrainingScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onNext: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ErsterStart.Training?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { state = ErsterStart.training(app) }
    Page(T.TRAINING_TITEL, onBack) {
        val s = state ?: return@Page
        if (s.blocked) {
            Text(T.TRAINING_GESPERRT)
        } else {
            Text(T.TRAINING_TEXT)
            if (!s.hasPracticeData) Button(enabled = !busy, onClick = {
                busy = true
                scope.launch { ErsterStart.createPracticeData(app); state = ErsterStart.training(app); busy = false }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.TRAINING_ANLEGEN) }
            if (!s.hasPracticeData) de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((true) to de.chc.rechnung.ui.components.OpenPoint("Übungsdaten (Knopf oben)")))
            T.AUFGABEN.forEachIndexed { n, a ->
                Step("${n + 1}. ${a.title}", a.text, status = { Status(a.id in s.done) }) {
                    OutlinedButton(enabled = s.hasPracticeData, onClick = { onOpen(a.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(a.button) }
                }
            }
        }
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.TRAINING_WEITER) }
    }
}

/** Setup part 2 (S4 step 4): own data, number range, backup, deleting the practice data. */
@Composable
fun EinrichtungScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ErsterStart.Einrichtung?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { state = ErsterStart.einrichtung(app) }
    Page(T.EINRICHTEN_TITEL, onBack) {
        val s = state ?: return@Page
        Text(T.EINRICHTEN_TEXT)
        Step(T.FIRMA_TITEL, T.FIRMA_TEXT, status = {
            Status(s.firma, if (s.firma) null else "Es fehlt: " + s.firmaFehlt.joinToString(", "))
        }) {
            OutlinedButton(onClick = { onOpen(Screen.Settings.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(T.FIRMA_BUTTON) }
        }
        Step(T.NUMMERN_TITEL, T.NUMMERN_TEXT, status = { Status(null, T.OPTIONAL) }) {
            OutlinedButton(onClick = { onOpen(Screen.Umstieg.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(T.NUMMERN_BUTTON) }
        }
        Step(T.BELEGE_TITEL, T.BELEGE_TEXT, status = { Status(null, if (de.chc.rechnung.Modules.belege) "Eingeschaltet" else "Ausgeschaltet") }) {
            // Sweep 747: a yes/no choice is the shared equal-size ChoiceRow, showing what is chosen.
            de.chc.rechnung.ui.components.ChoiceRow(
                options = listOf(true, false),
                selected = de.chc.rechnung.Modules.belege,
                label = { if (it) T.BELEGE_JA else T.BELEGE_NEIN },
                onSelect = { on -> scope.launch { de.chc.rechnung.Modules.setBelege(app, on) } },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Step(T.SICHERUNG_TITEL, T.SICHERUNG_TEXT, status = { Status(s.sicherung) }) {
            OutlinedButton(onClick = { onOpen(Screen.BackupWizard.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(T.SICHERUNG_BUTTON) }
        }
        Step(T.UEBUNG_TITEL, if (s.echtstart) T.UEBUNG_NICHT_MEHR else T.UEBUNG_TEXT, status = { Status(s.uebungsdaten == 0) }) {
            if (!s.echtstart && s.uebungsdaten > 0) OutlinedButton(enabled = !running, onClick = { confirm = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(T.UEBUNG_BUTTON) }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Button(onClick = { ErsterStart.mark(app, ErsterStart.EINGERICHTET_FLAG); onDone() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(T.FERTIG) }
    }
    if (confirm) LoudConfirmDialog(
        title = "Übungsdaten löschen?",
        confirmLabel = T.UEBUNG_BUTTON,
        confirmEnabled = !running,
        onConfirm = {
            running = true
            scope.launch {
                message = when (val r = PracticeData.delete(app)) {
                    is PracticeData.Result.Deleted -> "Gelöscht: ${de.chc.rechnung.ui.components.counted(r.invoices, "Rechnung oder Entwurf", "Rechnungen und Entwürfe")}, ${de.chc.rechnung.ui.components.counted(r.testCustomers, "Übungskunde", "Übungskunden")}. Sicherung vorher: ${r.backupFile}."
                    is PracticeData.Result.BackupFailed -> "Nicht gelöscht – die Sicherung vorher hat nicht geklappt: ${r.message}"
                    is PracticeData.Result.Refused -> r.message
                }
                state = ErsterStart.einrichtung(app)
                running = false
                confirm = false
            }
        },
        onDismiss = { if (!running) confirm = false }
    ) {
        CannotBeUndone()
        Text(T.UEBUNG_TEXT)
    }
}

/** „Erste Schritte“ (Hilfe): the three parts, re-openable at any time. */
@Composable
fun ErsteSchritteScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val app = rechnungApp()
    var training by remember { mutableStateOf<ErsterStart.Training?>(null) }
    var einrichtung by remember { mutableStateOf<ErsterStart.Einrichtung?>(null) }
    LaunchedEffect(Unit) { training = ErsterStart.training(app); einrichtung = ErsterStart.einrichtung(app) }
    Page(T.HUB_TITEL, onBack) {
        Text(T.HUB_TEXT)
        Step(T.RUNDGANG_TITEL, "Die sieben wichtigsten Stellen von Kontor, eine nach der anderen.", status = {}) {
            OutlinedButton(onClick = { onOpen(Screen.Rundgang.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Rundgang starten") }
        }
        Step(T.TRAINING_TITEL, "Mit Beispieldaten ausprobieren: Angebot umwandeln, Rechnung abschließen, Zahlung eintragen.", status = {
            training?.let { t -> if (!t.blocked) Text("${t.done.size} von ${T.AUFGABEN.size} Aufgaben erledigt", style = MaterialTheme.typography.labelLarge) }
        }) {
            OutlinedButton(onClick = { onOpen(Screen.Training.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Üben öffnen") }
        }
        Step(T.EINRICHTEN_TITEL, "Firmendaten, Rechnungsnummern, Sicherung und Übungsdaten löschen.", status = {
            einrichtung?.let { Status(it.fertig) }
        }) {
            OutlinedButton(onClick = { onOpen(Screen.Einrichtung.route) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Einrichten öffnen") }
        }
    }
}
