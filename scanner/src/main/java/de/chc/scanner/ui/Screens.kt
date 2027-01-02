package de.chc.scanner.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.chc.scanner.core.PageText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What kind of paper the user scans – decides the OCR page mode (lists keep their columns). */
enum class Kind(val label: String) { DOKUMENT("Rechnung / Beleg"), LISTE("Liste (Kunden, Preise)") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    // M #34: the shared bar from :ui-kit, so every style's bar (colour, rules, stripes) shows here too.
    de.chc.rechnung.ui.components.TopAppBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
        actions = { actions() },
    )
}

@Composable
private fun Thumb(file: File, modifier: Modifier, label: String? = null) {
    val bmp by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 4 }) }
    }
    Box(modifier.background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), label, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            ?: CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

// ------------------------------------------------------------------------------------------------ start

@Composable
fun StartScreen(
    scans: List<Pair<File, Int>>, onCamera: () -> Unit, onPickFiles: () -> Unit, onOpen: (File) -> Unit, onLicenses: () -> Unit,
    note: String? = null,
    status: @Composable () -> Unit = {},
) {
    Scaffold(topBar = { ScannerBar("Scanner", actions = { IconButton(onClick = onLicenses) { Icon(Icons.Filled.Info, "Open-Source-Lizenzen") } }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Papier fotografieren, Text lesen lassen, als PDF behalten – alles auf diesem Gerät, ohne Internet.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            item {
                Button(onClick = onCamera, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text("Seiten fotografieren")
                }
            }
            item {
                OutlinedButton(onClick = onPickFiles, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Foto oder PDF auswählen")
                }
            }
            if (note != null) item { NoteText(note) }
            item { status() }
            if (scans.isNotEmpty()) item { Text("Ihre Scans", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            // 770: scans are not part of Kontor's backup.
            if (scans.isNotEmpty()) item { Text("Scans liegen nur im Scanner auf diesem Gerät. Was Sie behalten möchten, teilen Sie als PDF oder übergeben es an Kontor.", style = MaterialTheme.typography.bodySmall) }
            items(scans, key = { it.first.name }) { (dir, pages) ->
                Card(onClick = { onOpen(dir) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(SimpleDateFormat("dd.MM.yyyy, HH:mm 'Uhr'", Locale.GERMANY).format(Date(dir.name.toLongOrNull() ?: 0)), fontWeight = FontWeight.SemiBold)
                        Text(if (pages == 1) "1 Seite" else "$pages Seiten", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ camera

@Composable
fun CameraScreen(
    shutter: Shutter, pages: List<File>, retaking: Int?, busy: Boolean, note: String?,
    onShoot: () -> Unit, onDone: () -> Unit, onBack: () -> Unit,
) {
    Scaffold(topBar = { ScannerBar(if (retaking != null) "Seite ${retaking + 1} neu aufnehmen" else "Seiten fotografieren", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(Color.Black)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                CameraPreview(shutter, Modifier.fillMaxSize())
                note?.let {
                    Text(it, color = Color.White, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                        .background(Color(0xAA101A33), MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Text("Blatt ganz ins Bild, möglichst auf dunklem Untergrund.", color = Color.White,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pages.takeLast(6)) { Thumb(it, Modifier.size(44.dp, 60.dp)) }
                }
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    if (busy) CircularProgressIndicator()
                    else Button(onClick = onShoot, shape = CircleShape, modifier = Modifier.size(68.dp), contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Filled.CameraAlt, "Foto aufnehmen", Modifier.size(30.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (retaking == null && pages.isNotEmpty())
                        FilledTonalButton(onClick = onDone, enabled = !busy) { Text("Fertig (${pages.size})") }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ pages

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagesScreen(
    pages: List<File>, kind: Kind, onKind: (Kind) -> Unit,
    onUp: (Int) -> Unit, onDown: (Int) -> Unit, onRetake: (Int) -> Unit, onDelete: (Int) -> Unit,
    onAdd: () -> Unit, onRead: () -> Unit, onBack: () -> Unit,
    note: String? = null,
    removed: Any? = null, onUndo: () -> Unit = {}, onUndoExpired: () -> Unit = {},
) {
    // ui-rules 7: removing a page can be taken back, so a „Rückgängig“ message instead of a question.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(removed) {
        if (removed == null) return@LaunchedEffect
        val result = snackbar.showSnackbar("Seite entfernt", "Rückgängig", duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) onUndo() else onUndoExpired()
    }
    Scaffold(
        topBar = { ScannerBar(if (pages.size == 1) "1 Seite" else "${pages.size} Seiten", onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (note != null) item { NoteText(note) }
                itemsIndexed(pages, key = { _, f -> f.name }) { i, f ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Thumb(f, Modifier.size(84.dp, 116.dp), "Seite ${i + 1}")
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text("Seite ${i + 1}", fontWeight = FontWeight.SemiBold)
                                Row {
                                    IconButton(onClick = { onUp(i) }, enabled = i > 0) { Icon(Icons.Filled.ArrowUpward, "Seite ${i + 1} nach vorne") }
                                    IconButton(onClick = { onDown(i) }, enabled = i < pages.lastIndex) { Icon(Icons.Filled.ArrowDownward, "Seite ${i + 1} nach hinten") }
                                    IconButton(onClick = { onRetake(i) }) { Icon(Icons.Filled.Refresh, "Seite ${i + 1} neu aufnehmen") }
                                    IconButton(onClick = { onDelete(i) }) { Icon(Icons.Filled.Delete, "Seite ${i + 1} entfernen") }
                                }
                            }
                        }
                    }
                }
                item { OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text("Seite hinzufügen") } }
            }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Was ist das?", style = MaterialTheme.typography.labelLarge)
                KindChoice(kind, onKind)
                de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints(pages.isEmpty() to de.chc.rechnung.ui.components.OpenPoint("mindestens eine Seite")))
                Button(onClick = onRead, enabled = pages.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Text lesen und PDF erstellen") }
            }
        }
    }
}

/** Material's check mark before a selected label, and the gap after it. */
private val CheckMark = 18.dp + 8.dp

/**
 * The two kinds side by side, or below each other where a label with its check mark no longer fits half the width on one
 * line. Only for enlarged text: at normal size the choice keeps its look, even where „Liste“ is a tight fit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KindChoice(kind: Kind, onKind: (Kind) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge // the label style of a segmented button
    val widest = with(density) { Kind.entries.maxOf { measurer.measure(it.label, style, maxLines = 1).size.width }.toDp() }
    if (density.fontScale > 1f && widest + CheckMark + 24.dp > maxWidth / 2) { // 24 dp: the button's own padding
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val group = this // one group for screen readers; each choice gets its own line inside it
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.entries.forEach { k ->
                    Row {
                        group.SegmentedButton(selected = kind == k, onClick = { onKind(k) }, shape = SegmentedButtonDefaults.itemShape(0, 1)) {
                            Text(k.label, Modifier.besideCheckMark())
                        }
                    }
                }
            }
        }
    } else {
        // Both halves are as high as the higher one, also when only one label wraps.
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Kind.entries.forEachIndexed { i, k ->
                SegmentedButton(selected = kind == k, onClick = { onKind(k) }, shape = SegmentedButtonDefaults.itemShape(i, Kind.entries.size),
                    modifier = Modifier.fillWrappedHeight()) { Text(k.label) }
            }
        }
    }
}

/** Wraps the label early enough to leave room for the check mark; Material itself does not count it. */
private fun Modifier.besideCheckMark(): Modifier = layout { measurable, constraints ->
    val room = if (constraints.hasBoundedWidth) (constraints.maxWidth - CheckMark.roundToPx()).coerceAtLeast(0) else constraints.maxWidth
    val label = measurable.measure(constraints.copy(minWidth = 0, maxWidth = room))
    layout(label.width, label.height) { label.place(0, 0) }
}

/**
 * As high as the row once a label wraps. With one line each, both halves keep Material's own height, which is a little
 * lower than the 48 dp touch area the row reserves.
 */
private fun Modifier.fillWrappedHeight(): Modifier = layout { measurable, constraints ->
    val wrapped = constraints.hasBoundedHeight && constraints.maxHeight > 48.dp.roundToPx()
    val half = measurable.measure(if (wrapped) constraints.copy(minHeight = constraints.maxHeight) else constraints)
    layout(half.width, half.height) { half.place(0, 0) }
}

// ------------------------------------------------------------------------------------------------ working

@Composable
fun WorkingScreen(done: Int, total: Int) {
    Scaffold(topBar = { ScannerBar("Text wird gelesen") }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Seite ${minOf(done + 1, total)} von $total", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text("Das dauert pro Seite ein paar Sekunden. Alles bleibt auf diesem Gerät.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ------------------------------------------------------------------------------------------------ result

@Composable
fun ResultScreen(
    texts: List<PageText>, kind: Kind, pdfSizeKb: Long,
    onSharePdf: () -> Unit, onShareText: () -> Unit, onShareCsv: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit,
    onFields: () -> Unit = {},
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(topBar = { ScannerBar("Ergebnis", onBack, actions = { IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Scan löschen") } }) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (texts.any { it.looksHandwritten }) HandwritingNote()
                if (texts.all { it.text.isBlank() }) Text("Auf den Seiten wurde kein Text gefunden. Das PDF ist trotzdem gespeichert.")
                texts.forEachIndexed { i, t ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Seite ${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            SelectionContainer { Text(t.text.trim().ifEmpty { "(kein Text)" }, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PDF mit durchsuchbarem Text, $pdfSizeKb KB", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onFields, modifier = Modifier.fillMaxWidth()) { Text("Werte übernehmen") }
                OutlinedButton(onClick = onSharePdf, modifier = Modifier.fillMaxWidth()) { Text("PDF teilen") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onShareText, modifier = Modifier.weight(1f)) { Text("Text teilen") }
                    if (kind == Kind.LISTE) OutlinedButton(onClick = onShareCsv, modifier = Modifier.weight(1f)) { Text("Als Tabelle (CSV)") }
                    else OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Text kopieren") }
                }
            }
        }
    }
    // ui-rules 7: a deleted scan can't be brought back, so the loud warning.
    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Scan löschen?",
        confirmLabel = "Scan löschen",
        onConfirm = { confirmDelete = false; onDelete() },
        onDismiss = { confirmDelete = false },
    ) { Text("Das PDF und die Fotos dieses Scans werden von diesem Gerät gelöscht. Bereits geteilte Dateien bleiben, wo sie sind.") }
}

/** A short message from the last action (a file that couldn't be opened, reading failed …). */
@Composable
private fun NoteText(note: String) {
    Text(note, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun HandwritingNote() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Text("Handschrift erkannt – automatisches Lesen ist in Entwicklung. Bitte prüfen Sie den Text besonders genau " +
            "oder tippen Sie die Angaben selbst ab. Das Foto ist im PDF gespeichert.",
            Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.bodyMedium)
    }
}

// ------------------------------------------------------------------------------------------------ licences

@Composable
fun LicensesScreen(text: String, onBack: () -> Unit) {
    Scaffold(topBar = { ScannerBar("Open-Source-Lizenzen", onBack) }) { pad ->
        SelectionContainer {
            Text(text, Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * The shared "ohne Kontor" notice (storyboard proposal 3). The Scanner works alone, so it names only what is missing:
 * the direct hand-over to Kontor. Nothing shows while a trusted Kontor is there.
 */
@Composable
fun ScannerKontorNotice() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val absence = androidx.compose.runtime.remember {
        when {
            de.chc.verbund.KontorClient.kontorPackage(context) != null -> null
            de.chc.verbund.Verbund.KONTOR_PACKAGES.any { de.chc.verbund.Verbund.isInstalled(context, it) } ->
                de.chc.rechnung.ui.components.KontorAbsence.NOT_ANSWERING
            else -> de.chc.rechnung.ui.components.KontorAbsence.MISSING
        }
    } ?: return
    de.chc.rechnung.ui.components.KontorNoticeCard(
        appName = "Scanner",
        absence = absence,
        onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) },
        title = "Scanner arbeitet auch ohne Kontor",
        missingText = "Ohne Kontor fehlt nur eins: „Übernehmen“ legt Rechnungen und Tabellen nicht direkt in Kontor ab, " +
            "sondern bietet die Datei zum Teilen an. Alles andere funktioniert wie gewohnt.",
    )
}
