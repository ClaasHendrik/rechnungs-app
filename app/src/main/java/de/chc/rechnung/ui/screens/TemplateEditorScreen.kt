package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.Checkbox

import android.Manifest
import de.chc.rechnung.ui.components.OutlinedTextField
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.BlankAreaDetector
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.print.InvoiceRenderData
import de.chc.rechnung.print.VordruckBackgroundImport
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateEditorScreen(templateId: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(TemplateMode.OVERLAY_ON_BLANK) }
    var pageWidthMm by remember { mutableFloatStateOf(210f) }
    var pageHeightMm by remember { mutableFloatStateOf(297f) }
    var lineItemsStartYMm by remember { mutableFloatStateOf(100f) }
    var lineItemsRowHeightMm by remember { mutableFloatStateOf(7f) }
    var lineItemsMaxRows by remember { mutableIntStateOf(12) }
    val positions = remember { mutableStateMapOf<TemplateField, FieldPosition>() }
    var selectedField by remember { mutableStateOf<TemplateField?>(null) }
    var showAddFieldMenu by remember { mutableStateOf(false) }

    // Vordruck-Foto (calibration background photo/scan) + best-effort blank-area detection.
    var backgroundImagePath by remember { mutableStateOf<String?>(null) }
    var backgroundBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var candidates by remember { mutableStateOf<List<BlankAreaDetector.Candidate>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var assignCandidate by remember { mutableStateOf<BlankAreaDetector.Candidate?>(null) }
    // Saveable: survives the activity being recreated while the camera app is open.
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var isDefault by remember { mutableStateOf(false) }
    // Not editable here, but must survive a save (columns of a calibrated form, fixed pre-printed rows).
    var columnsJson by remember { mutableStateOf(TemplateJson.encodeColumns(TemplateJson.defaultColumns())) }
    var overlayOptionsJson by remember { mutableStateOf<String?>(null) }
    var removeBackgroundOnSave by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(templateId) {
        if (templateId != 0L) {
            app.database.invoiceTemplateDao().getById(templateId)?.let { t ->
                name = t.name; mode = t.mode; pageWidthMm = t.pageWidthMm; pageHeightMm = t.pageHeightMm
                lineItemsStartYMm = t.lineItemsStartYMm; lineItemsRowHeightMm = t.lineItemsRowHeightMm
                lineItemsMaxRows = t.lineItemsMaxRows
                isDefault = t.isDefault
                columnsJson = t.lineItemColumnsJson.ifBlank { TemplateJson.encodeColumns(TemplateJson.defaultColumns()) }
                overlayOptionsJson = t.overlayOptionsJson
                positions.clear()
                positions.putAll(TemplateJson.decodeFieldPositions(t.fieldPositionsJson))
                backgroundImagePath = t.backgroundImagePath
                val bmp = t.backgroundImagePath?.let { path ->
                    withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                }
                backgroundBitmap = bmp
                // Path points at a file that no longer exists → treat as "no background".
                if (bmp == null) backgroundImagePath = null
            }
        }
        loaded = true
    }

    fun rescanBlankAreas() {
        val bitmap = backgroundBitmap ?: run { candidates = emptyList(); return }
        scope.launch {
            isScanning = true
            candidates = withContext(Dispatchers.Default) {
                BlankAreaDetector.findBlankRegions(bitmap, pageWidthMm, pageHeightMm)
            }
            isScanning = false
        }
    }

    fun applyImportedBitmap(bitmap: Bitmap?) {
        if (bitmap == null) { importMessage = "Bild konnte nicht geladen werden."; return }
        if (templateId == 0L) return
        importMessage = null
        scope.launch {
            val path = withContext(Dispatchers.IO) { VordruckBackgroundImport.saveForTemplate(context, templateId, bitmap) }
            backgroundImagePath = path
            backgroundBitmap = bitmap
            removeBackgroundOnSave = false
        }
    }

    // The file itself is only deleted on "Speichern", so backing out without saving keeps the template intact.
    fun removeBackground() {
        candidates = emptyList()
        backgroundBitmap = null
        backgroundImagePath = null
        removeBackgroundOnSave = true
    }

    // Re-scan whenever a background is shown (also when reopening a saved template).
    LaunchedEffect(backgroundBitmap, pageWidthMm, pageHeightMm) {
        if (backgroundBitmap != null) rescanBlankAreas()
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { VordruckBackgroundImport.loadBitmap(context, uri, isPdf = false) }
                applyImportedBitmap(bitmap)
            }
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) importMessage = "Ohne Kamera-Berechtigung kein Foto — alternativ \"Datei importieren\" nutzen."
        if (granted) {
            val uri = VordruckBackgroundImport.createCameraCaptureUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val isPdf = context.contentResolver.getType(uri) == "application/pdf"
                val bitmap = withContext(Dispatchers.IO) { VordruckBackgroundImport.loadBitmap(context, uri, isPdf) }
                applyImportedBitmap(bitmap)
            }
        }
    }

    fun startCameraCapture() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = VordruckBackgroundImport.createCameraCaptureUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun buildTemplate(): InvoiceTemplate = InvoiceTemplate(
        id = templateId,
        name = name.ifBlank { "Vordruck" },
        mode = mode,
        pageWidthMm = pageWidthMm,
        pageHeightMm = pageHeightMm,
        fieldPositionsJson = TemplateJson.encodeFieldPositions(positions),
        lineItemsStartYMm = lineItemsStartYMm,
        lineItemsRowHeightMm = lineItemsRowHeightMm,
        lineItemsMaxRows = lineItemsMaxRows,
        lineItemColumnsJson = columnsJson,
        isDefault = isDefault,
        backgroundImagePath = backgroundImagePath,
        overlayOptionsJson = overlayOptionsJson
    )

    fun sampleRenderData(business: BusinessSettings): InvoiceRenderData = InvoiceRenderData(
        invoiceNumberOrDraftLabel = business.previewNextInvoiceNumber(),
        invoiceDate = LocalDate.now(),
        performanceDate = LocalDate.now(),
        paymentTermsDays = business.defaultPaymentTermsDays,
        customer = Customer(name = "Max Mustermann GmbH", street = "Beispielstraße 12", postalCode = "12345", city = "Musterstadt"),
        lineItems = listOf(
            InvoiceLineItem(invoiceId = 0, position = 0, description = "Beratungsleistung Testposition", quantity = 2.0, unit = "Std.", unitPriceNet = 120.0, taxRateType = TaxRateType.STANDARD),
            InvoiceLineItem(invoiceId = 0, position = 1, description = "Zweite Testposition", quantity = 1.0, unit = "Stück", unitPriceNet = 49.5, taxRateType = TaxRateType.STANDARD)
        ),
        business = business,
        kleinunternehmer = business.isKleinunternehmer
    )

    fun saveTemplate() {
        scope.launch {
            if (removeBackgroundOnSave && templateId != 0L) VordruckBackgroundImport.deleteForTemplate(context, templateId)
            app.database.invoiceTemplateDao().upsert(buildTemplate())
            onDone()
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) { saveTemplate() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (templateId == 0L) "Neuer Vordruck" else "Vordruck bearbeiten") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val business = app.settingsRepository.settingsFlow.first()
                            val template = buildTemplate()
                            InvoicePrinting.print(context, "Testdruck ${template.name}", template) {
                                InvoicePdfRenderer.render(template, sampleRenderData(business))
                            }
                        }
                    }) { Icon(Icons.Filled.Print, contentDescription = "Testdruck") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { saveTemplate() }) { Text("Speichern") }
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            // Tablet in landscape: settings left, the calibration canvas right.
            val wide = maxWidth >= 840.dp && mode == TemplateMode.OVERLAY_ON_BLANK
            val canvasBlock: @Composable () -> Unit = {
                HorizontalDivider()
                Text("Positionen kalibrieren", fontWeight = FontWeight.Bold)
                Text(
                    "Feld antippen und ziehen, um es zu verschieben. Anschließend feinjustieren und mit dem Druck-Symbol oben auf einem leeren Blatt gegen das echte Formular prüfen.",
                    style = MaterialTheme.typography.bodySmall
                )

                TemplateCanvas(
                    pageWidthMm = pageWidthMm,
                    pageHeightMm = pageHeightMm,
                    positions = positions,
                    selectedField = selectedField,
                    backgroundBitmap = backgroundBitmap,
                    candidates = candidates,
                    onSelect = { selectedField = it },
                    onDrag = { field, dxMm, dyMm ->
                        val current = positions[field] ?: return@TemplateCanvas
                        positions[field] = current.copy(
                            xMm = (current.xMm + dxMm).coerceIn(0f, pageWidthMm),
                            yMm = (current.yMm + dyMm).coerceIn(0f, pageHeightMm)
                        )
                    },
                    onCandidateTap = { assignCandidate = it }
                )
            }
            val controlsBlock: @Composable (Boolean) -> Unit = { includeCanvas ->
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name des Vordrucks") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                FilterChip(selected = mode == TemplateMode.OVERLAY_ON_BLANK, onClick = { mode = TemplateMode.OVERLAY_ON_BLANK }, label = { Text("Auf Vordruck drucken") })
                FilterChip(selected = mode == TemplateMode.FORM_LAYOUT, onClick = { mode = TemplateMode.FORM_LAYOUT }, label = { Text("Formular-Layout") })
                FilterChip(selected = mode == TemplateMode.FULL_LAYOUT, onClick = { mode = TemplateMode.FULL_LAYOUT }, label = { Text("Eigenes Layout") })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MmField("Seitenbreite (mm)", pageWidthMm) { pageWidthMm = it }
                MmField("Seitenhöhe (mm)", pageHeightMm) { pageHeightMm = it }
            }

            if (mode == TemplateMode.FORM_LAYOUT) {
                Card {
                    Text(
                        "Im \"Formular-Layout\" druckt die App die komplette Rechnung auf Normalpapier im Stil des Papierformulars: Briefkopf, \"Kunde:\", Tabelle Menge/Sorte/Einzelpreis/Gesamtpreis (nur die verkauften Positionen), Gesamtsumme und Rechnungsbetrag, Hinweise, Schlusstext, Bankverbindung. Name, Adresse, Kontakt, Bank und die Texte kommen aus \"Optionen\". Mit dem Druck-Symbol oben eine Testrechnung ansehen.",
                        Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (mode == TemplateMode.FULL_LAYOUT) {
                Card {
                    Text(
                        "Im Modus \"Eigenes Layout\" gestaltet die App die komplette Rechnung selbst (Kopfzeile, Tabelle, Summen) — es müssen keine Feldpositionen kalibriert werden. Mit dem Druck-Symbol oben können Sie eine Testrechnung auf leerem Papier prüfen.",
                        Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                HorizontalDivider()
                Text("Vordruck-Foto (optional)", fontWeight = FontWeight.Bold)
                if (templateId == 0L) {
                    Text(
                        "Vordruck erst speichern — danach kann hier ein Foto oder eine Datei des echten Formulars als Kalibrierungshilfe hinzugefügt werden.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(
                        "Fotografieren Sie das leere Formular oder importieren Sie es als Bild/PDF. Es wird nur als blasser Hintergrund zur Kalibrierung angezeigt — nie mitgedruckt. Die App schlägt zusätzlich hell wirkende Bereiche vor, die auf einzelne Felder getippt werden können.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { startCameraCapture() }) { Text("Foto aufnehmen") }
                        OutlinedButton(onClick = { importFileLauncher.launch(arrayOf("image/*", "application/pdf")) }) { Text("Datei importieren") }
                        if (backgroundImagePath != null) {
                            OutlinedButton(onClick = { removeBackground() }) { Text("Entfernen") }
                        }
                    }
                    importMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (isScanning) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Durchsuche Foto nach freien Bereichen…", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (backgroundImagePath != null && candidates.isNotEmpty()) {
                        Text(
                            "${candidates.size} mögliche freie Bereiche gefunden — im Bild unten antippen, um ein Feld zuzuweisen (reine Vermutung, keine echte Formularerkennung).",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (includeCanvas) canvasBlock()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box {
                        OutlinedButton(onClick = { showAddFieldMenu = true }) { Text("+ Feld hinzufügen") }
                        DropdownMenu(expanded = showAddFieldMenu, onDismissRequest = { showAddFieldMenu = false }) {
                            TemplateField.values().filter { it !in positions.keys }.forEach { field ->
                                DropdownMenuItem(text = { Text(field.label) }, onClick = {
                                    positions[field] = FieldPosition(pageWidthMm / 4, pageHeightMm / 4)
                                    selectedField = field
                                    showAddFieldMenu = false
                                })
                            }
                        }
                    }
                }

                selectedField?.let { field ->
                    positions[field]?.let { pos ->
                        FieldInspector(
                            field = field,
                            pos = pos,
                            onChange = { positions[field] = it },
                            onRemove = { positions.remove(field); selectedField = null }
                        )
                    }
                }

                HorizontalDivider()
                Text("Positionstabelle (Rechnungspositionen)", fontWeight = FontWeight.Bold)
                Text("Die Tabelle beginnt an der X-Position des Feldes \"${TemplateField.LINE_ITEMS_TABLE.label}\" oben.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MmField("Start Y (mm)", lineItemsStartYMm) { lineItemsStartYMm = it }
                    MmField("Zeilenhöhe (mm)", lineItemsRowHeightMm) { lineItemsRowHeightMm = it }
                }
                OutlinedTextField(
                    value = lineItemsMaxRows.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { lineItemsMaxRows = it } },
                    label = { Text("Max. Positionen pro Seite") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(0.45f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        controlsBlock(false)
                        Spacer(Modifier.height(72.dp))
                    }
                    VerticalDivider()
                    Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        canvasBlock()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    controlsBlock(true)
                }
            }
        }

        assignCandidate?.let { candidate ->
            AlertDialog(
                onDismissRequest = { assignCandidate = null },
                title = { Text("Feld zuweisen") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Welches Feld gehört an diese Stelle?", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        TemplateField.values().forEach { field ->
                            TextButton(onClick = {
                                positions[field] = (positions[field] ?: FieldPosition(candidate.xMm, candidate.yMm)).copy(
                                    xMm = candidate.xMm, yMm = candidate.yMm
                                )
                                selectedField = field
                                candidates = candidates - candidate
                                assignCandidate = null
                            }) { Text(field.label) }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { assignCandidate = null }) { Text("Abbrechen") }
                }
            )
        }
    }
}

@Composable
private fun MmField(label: String, value: Float, onChange: (Float) -> Unit) {
    var text by remember(value) { mutableStateOf(formatMm(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; it.replace(",", ".").toFloatOrNull()?.let(onChange) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.width(160.dp)
    )
}

private fun formatMm(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else String.format("%.1f", v)

@Composable
private fun TemplateCanvas(
    pageWidthMm: Float,
    pageHeightMm: Float,
    positions: Map<TemplateField, FieldPosition>,
    selectedField: TemplateField?,
    onSelect: (TemplateField) -> Unit,
    onDrag: (TemplateField, Float, Float) -> Unit,
    backgroundBitmap: Bitmap? = null,
    candidates: List<BlankAreaDetector.Candidate> = emptyList(),
    onCandidateTap: (BlankAreaDetector.Candidate) -> Unit = {}
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = widthPx * (pageHeightMm / pageWidthMm)
        val heightDp = with(density) { heightPx.toDp() }
        val mmPerPx = pageWidthMm / widthPx

        Box(
            Modifier
                .width(maxWidth)
                .height(heightDp)
                .background(Color.White)
                .border(1.dp, Color.Gray)
        ) {
            backgroundBitmap?.let { bmp ->
                val image = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = image,
                    contentDescription = "Vordruck-Foto",
                    // Stretched to the page exactly like BlankAreaDetector assumes, so markers line up.
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize().alpha(0.45f)
                )
            }

            for (candidate in candidates) {
                val xDp = with(density) { (candidate.xMm / mmPerPx).toDp() }
                val yDp = with(density) { (candidate.yMm / mmPerPx).toDp() }
                Box(
                    Modifier
                        .offset(x = xDp, y = yDp)
                        .background(Color(0x55FFA000))
                        .border(1.dp, Color(0xFFFF6F00))
                        .clickable { onCandidateTap(candidate) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text("?", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            for ((field, pos) in positions) {
                val xDp = with(density) { (pos.xMm / mmPerPx).toDp() }
                val yDp = with(density) { (pos.yMm / mmPerPx).toDp() }
                val isSelected = field == selectedField
                Box(
                    Modifier
                        .offset(x = xDp, y = yDp)
                        .background(if (isSelected) Color(0xFFBFE3D0) else Color(0xFFEFEFEF))
                        .border(1.dp, if (isSelected) Color(0xFF1B4332) else Color.LightGray)
                        .pointerInput(field) {
                            detectDragGestures(
                                onDragStart = { onSelect(field) }
                            ) { change, dragAmount ->
                                change.consume()
                                onDrag(field, dragAmount.x * mmPerPx, dragAmount.y * mmPerPx)
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(field.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun FieldInspector(field: TemplateField, pos: FieldPosition, onChange: (FieldPosition) -> Unit, onRemove: () -> Unit) {
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(field.label, fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "Feld entfernen") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MmField("X (mm)", pos.xMm) { onChange(pos.copy(xMm = it)) }
                MmField("Y (mm)", pos.yMm) { onChange(pos.copy(yMm = it)) }
                MmField("Schriftgröße", pos.fontSizePt) { onChange(pos.copy(fontSizePt = it)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pos.bold, onCheckedChange = { onChange(pos.copy(bold = it)) })
                    Text("Fett")
                }
                HAlign.values().forEach { align ->
                    FilterChip(selected = pos.align == align, onClick = { onChange(pos.copy(align = align)) }, label = { Text(align.name) })
                }
            }
        }
    }
}
