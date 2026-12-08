package de.chc.kontor.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.chc.kontor.desktop.BuildInfo
import de.chc.kontor.desktop.domain.de
import java.time.format.DateTimeFormatter

/** Hooks to the platform (file dialogs, printing, mail). Screens never call AWT directly, so they render headless. */
interface Platform {
    fun pickStandFile(): java.io.File?
    fun runDocAction(action: DocAction)
    /** Level B: receipt photos/PDFs (JPG, PNG, PDF). */
    fun pickReceiptFiles(multiple: Boolean): List<java.io.File> = emptyList()
    fun pickFolder(title: String): java.io.File? = null
    fun pickChangeFile(): java.io.File? = null
    /** Save dialog for [bytes]; the file written, or null when cancelled. */
    fun saveBytes(suggestedName: String, bytes: ByteArray): java.io.File? = null
}

sealed interface DocAction {
    data class Print(val docs: List<de.chc.kontor.desktop.documents.Doc>) : DocAction
    data class Mail(val docs: List<de.chc.kontor.desktop.documents.Doc>) : DocAction
    data class SaveAs(val doc: de.chc.kontor.desktop.documents.Doc, val csv: Boolean = false) : DocAction
    data class SaveExport(val suggestedName: String, val onSaved: () -> Unit = {}, val write: (java.io.OutputStream) -> Unit) : DocAction
}

object NoPlatform : Platform {
    override fun pickStandFile(): java.io.File? = null
    override fun runDocAction(action: DocAction) {}
}

@Composable
fun KontorApp(state: AppState, platform: Platform) {
    KontorTheme(legible = state.legible) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (state.stand == null) WelcomeScreen(state, platform) else MainScreen(state, platform)
            state.pending?.takeIf { it.encrypted }?.let { PasswordDialog(state) }
            if (state.stand != null) {
                CustomerEditDialog(state)
                ReceiptDialog(state, platform)
                DecisionDialog(state, platform)
                PendingLockedDialog(state)
            }
            state.message?.let { m ->
                AlertDialog(onDismissRequest = { state.message = null }, confirmButton = { TextButton({ state.message = null }) { Text("OK") } }, text = { Text(m) })
            }
        }
    }
}

@Composable
fun KontorLockup(height: Int = 56) {
    val painter = remember {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("logos/kontor-lockup-light.svg")
        stream?.use { loadSvgPainter(it, Density(1f)) }
    }
    if (painter != null) Image(painter, "Kontor", Modifier.height(height.dp))
    else Text("Kontor", style = MaterialTheme.typography.headlineLarge)
}

// ------------------------------------------------------------------------------------------------ welcome
@Composable
fun WelcomeScreen(state: AppState, platform: Platform) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        KontorLockup(64)
        Spacer(Modifier.height(24.dp))
        Text("Willkommen bei Kontor ${BuildInfo.APP}", style = MaterialTheme.typography.headlineMedium)
        Text("Hier sehen, drucken und versenden Sie Ihre Daten vom Tablet – am großen Bildschirm. Kunden, Notizen und Belege können Sie auch hier pflegen.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { platform.pickStandFile()?.let { state.pick(it) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp, vertical = 16.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = K.colors.accentFill, contentColor = K.colors.onAccent)) {
            Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(10.dp)); Text("Stand vom Tablet öffnen", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(32.dp))
        Row(Modifier.widthIn(max = 980.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Step(1, "Am Tablet", "Optionen → PC → „Für den PC bereitstellen“. Kontor speichert eine verschlüsselte Datei.", Modifier.weight(1f))
            Step(2, "Datei bringen", "Per USB-Stick, Kabel oder einen Ordner, den Sie ohnehin synchronisieren.", Modifier.weight(1f))
            Step(3, "Hier öffnen", "„Stand vom Tablet öffnen“ und das Passwort Ihrer Datensicherung eingeben.", Modifier.weight(1f))
        }
        if (state.recent.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            Card(Modifier.widthIn(max = 980.dp), title = "Letzte Stände auf diesem PC") {
                Text("Kontor bewahrt die letzten 5 Stände verschlüsselt auf. Zum Öffnen brauchen Sie wieder das Passwort.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (e in state.recent) ListRow(false, { state.pick(e.file) }) {
                    Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    TwoLines(
                        "Stand vom " + (e.createdAt?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) ?: "?") + " – " + e.deviceLabel,
                        "${e.customers} Kunden · ${e.invoices} Rechnungen" + if (!e.hasDocuments) " · ohne PDFs" else "",
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Kontor ${BuildInfo.APP} ${BuildInfo.VERSION} für ${de.chc.kontor.desktop.platform.Os.displayName} · Ihre Daten bleiben auf Ihren Geräten – kein Konto, keine Cloud.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Step(n: Int, title: String, text: String, modifier: Modifier) {
    Card(modifier) {
        Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Text("$n", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PasswordDialog(state: AppState) {
    var pw by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = { state.cancelPending() },
        title = { Text("Passwort der Datensicherung") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Die Datei „${state.pending?.name}“ ist verschlüsselt. Bitte geben Sie das Passwort ein, das Sie am Tablet für die Datensicherung festgelegt haben.")
                OutlinedTextField(pw, { pw = it }, Modifier.fillMaxWidth().focusRequester(focus).onKeyEvent { if (it.key == Key.Enter) { state.open(pw); true } else false },
                    label = { Text("Passwort") }, singleLine = true, isError = state.error != null,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(show, { show = it }); Text("Passwort anzeigen")
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button({ state.open(pw) }) { Text("Öffnen") } },
        dismissButton = { TextButton({ state.cancelPending() }) { Text("Abbrechen") } },
    )
}

// ------------------------------------------------------------------------------------------------ main
private fun Area.icon(): ImageVector = when (this) {
    Area.HOME -> Icons.Outlined.Home; Area.INVOICES -> Icons.Outlined.ReceiptLong; Area.PAYMENTS -> Icons.Outlined.Payments; Area.OFFERS -> Icons.Outlined.RequestQuote
    Area.ORDERS -> Icons.Outlined.LocalShipping; Area.CUSTOMERS -> Icons.Outlined.People; Area.PRODUCTS -> Icons.Outlined.Inventory2
    Area.BELEGE -> Icons.Outlined.Savings; Area.RECEIVED -> Icons.Outlined.MarkEmailRead; Area.EXPORT -> Icons.Outlined.WorkOutline
    Area.CHANGES -> Icons.Outlined.SyncAlt
}

@Composable
private fun Area.dot(): Color? = when (this) {
    Area.INVOICES, Area.PAYMENTS, Area.CUSTOMERS -> K.colors.moduleInvoices; Area.OFFERS -> K.colors.moduleOffers
    Area.ORDERS -> K.colors.moduleOrders; Area.BELEGE -> K.colors.moduleBelege; else -> null
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MainScreen(state: AppState, platform: Platform) {
    // Receipt way 3: the watched folder is checked every 3 seconds while a Stand is open.
    LaunchedEffect(state.watchFolder, state.session) {
        while (state.watchFolder != null && state.session != null) {
            runCatching { state.pollWatchFolder() }
            kotlinx.coroutines.delay(3000)
        }
    }
    // Receipt way 2: files dropped anywhere on the window. A Stand file opens instead.
    val drop = remember(state) {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                val data = event.dragData() as? androidx.compose.ui.draganddrop.DragData.FilesList ?: return false
                val files = data.readFiles().mapNotNull { runCatching { java.io.File(java.net.URI(it)) }.getOrNull() }.filter { it.isFile }
                if (files.isEmpty()) return false
                files.firstOrNull { it.extension.lowercase() in setOf("rabk", "zip") }?.let { state.pick(it); return true }
                if (state.session == null) return false
                state.addIncoming(files.map { IncomingFile(it.name, it.readBytes(), "hereingezogen") })
                return true
            }
        }
    }
    Row(Modifier.fillMaxSize().dragAndDropTarget(shouldStartDragAndDrop = { true }, target = drop)) {
        NavigationRail(Modifier.fillMaxHeight().width(112.dp), containerColor = K.colors.card) {
            Spacer(Modifier.height(8.dp))
            for (a in Area.entries) NavigationRailItem(
                selected = state.area == a, onClick = { state.listNav = null; state.area = a },
                icon = { Box { Icon(a.icon(), null); a.dot()?.let { c -> Box(Modifier.align(Alignment.TopEnd).padding(start = 18.dp)) { Dot(c) } } } },
                label = { Text(a.label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, maxLines = 2) },
                colors = NavigationRailItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
            )
        }
        Box(Modifier.fillMaxHeight().width(1.dp).background(K.colors.hairline))
        Column(Modifier.fillMaxSize()) {
            DataAgeBand(state, platform)
            Box(Modifier.fillMaxSize().padding(20.dp)) {
                if (state.area in setOf(Area.HOME, Area.PAYMENTS, Area.PRODUCTS, Area.EXPORT, Area.CHANGES)) state.listNav = null
                when (state.area) {
                    Area.HOME -> HomeScreen(state)
                    Area.INVOICES -> InvoicesScreen(state, platform)
                    Area.PAYMENTS -> PaymentsScreen(state, platform)
                    Area.OFFERS -> OffersScreen(state, platform)
                    Area.ORDERS -> OrdersScreen(state, platform)
                    Area.CUSTOMERS -> CustomersScreen(state, platform)
                    Area.PRODUCTS -> ProductsScreen(state, platform)
                    Area.BELEGE -> BelegeScreen(state, platform)
                    Area.RECEIVED -> ReceivedScreen(state, platform)
                    Area.EXPORT -> ExportScreen(state, platform)
                    Area.CHANGES -> ChangesScreen(state, platform)
                }
            }
        }
    }
}

/** "Stand vom … – vom Tablet „Hauptgerät“"; amber after 7 days (spec §2). */
@Composable
fun DataAgeBand(state: AppState, platform: Platform) {
    val s = state.stand ?: return
    val old = s.isOld(state.now)
    Row(
        Modifier.fillMaxWidth().background(if (old) K.colors.amberBand else MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (old) Icon(Icons.Outlined.WarningAmber, null, tint = K.colors.warning)
        Column(Modifier.weight(1f)) {
            Text(s.bandText(), style = MaterialTheme.typography.titleSmall)
            Text(
                if (old) "Dieser Stand ist ${s.ageDays(state.now)} Tage alt. Neuen Stand vom Tablet holen, damit Sie aktuelle Zahlen sehen."
                else "Kunden, interne Notizen und Belege können Sie hier ändern – alles andere am Tablet." + if (!s.hasDocuments) " Dieser Stand enthält keine PDFs." else "",
                style = MaterialTheme.typography.bodySmall, color = if (old) K.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PendingChip(state)
        FontMenu(state)
        OutlinedButton({ platform.pickStandFile()?.let { state.pick(it) } }) { Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("Anderen Stand öffnen") }
        TextButton({ state.close() }) { Icon(Icons.Outlined.Close, null); Spacer(Modifier.width(4.dp)); Text("Schließen") }
    }
}

/** A8: font "Besonders gut lesbar" – follows the tablet by default, switchable on the PC (Claas, 06.12.). */
@Composable
fun FontMenu(state: AppState) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box {
        TextButton({ open = true }) {
            Icon(Icons.Outlined.TextFields, null); Spacer(Modifier.width(4.dp))
            Text("Ansicht")
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            val tablet = state.stand?.settings?.legibleFont ?: false
            fun item(label: String, v: Boolean?) = @Composable {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text((if (state.legibleOverride == v) "✓  " else "    ") + label) },
                    onClick = { state.setLegible(v); open = false },
                )
            }
            item("Schrift wie am Tablet (" + (if (tablet) "besonders gut lesbar" else "Standard") + ")", null)()
            item("Schrift Standard", false)()
            item("Schrift besonders gut lesbar", true)()
            androidx.compose.material3.HorizontalDivider()
            androidx.compose.material3.DropdownMenuItem(
                text = { Text((if (state.showHelp) "✓  " else "    ") + "Hilfetexte anzeigen") },
                onClick = { state.setHelp(!state.showHelp); open = false },
            )
        }
    }
}
