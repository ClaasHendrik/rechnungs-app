package de.chc.scanner

import de.chc.rechnung.ui.theme.installKontorSplash
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import de.chc.scanner.core.ListCsv
import de.chc.scanner.ui.CameraScreen
import de.chc.scanner.ui.QuotaCard
import de.chc.scanner.ui.QuotaUsedUpDialog
import de.chc.scanner.ui.FieldsScreen
import de.chc.verbund.ScannerHandover
import de.chc.scanner.ui.Kind
import de.chc.scanner.ui.LicensesScreen
import de.chc.scanner.ui.PagesScreen
import de.chc.scanner.ui.ResultScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.Shutter
import de.chc.scanner.ui.StartScreen
import de.chc.scanner.ui.WorkingScreen
import java.io.File

class MainActivity : ComponentActivity() {
    private val model: ScanModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installKontorSplash(savedInstanceState) // start screen like Kontor (M #40)
        super.onCreate(savedInstanceState)
        setContent { RechnungTheme { ScannerApp(model); de.chc.rechnung.ui.components.DamagedFiles.Notice() } }
    }

    override fun onResume() {
        super.onResume()
        val app = application as ScannerApplication
        Thread { runCatching { app.refreshLook() } }.start()
    }
}

@Composable
fun ScannerApp(model: ScanModel) {
    val context = LocalContext.current
    val shutter = remember { Shutter() }
    val camPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) model.startCamera()
        else Toast.makeText(context, "Ohne Kamera-Erlaubnis können Sie Fotos oder PDFs auswählen.", Toast.LENGTH_LONG).show()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { model.addFiles(it) }
    val openCamera = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) model.startCamera()
        else camPermission.launch(Manifest.permission.CAMERA)
    }
    val pick = { picker.launch(arrayOf("image/*", "application/pdf")) }

    BackHandler(enabled = model.screen != Screen.Start && model.screen !is Screen.Working) { model.back() }

    if (model.quotaBlocked) QuotaUsedUpDialog { model.quotaBlocked = false }
    when (val s = model.screen) {
        Screen.Start -> StartScreen(model.scans, onCamera = openCamera, onPickFiles = pick, onOpen = model::open, onLicenses = { model.screen = Screen.Licenses }, note = model.note, status = {
            QuotaCard(model.quota, model.unlimited, model.kontorPaid, BuildConfig.TEST_UNLOCKED, model.tryQuota,
                onTryQuota = model::changeTryQuota, onStartWindow = model::startWindow)
            de.chc.scanner.ui.ScannerKontorNotice()
        })
        is Screen.Camera -> CameraScreen(
            shutter, model.pages, s.retake, model.busy, model.note,
            onShoot = {
                val raw = File(context.cacheDir, "camera/raw_${System.nanoTime()}.jpg")
                shutter.take(context, raw) { f ->
                    if (f != null) model.addPhoto(f, s.retake) else model.note = "Die Aufnahme hat nicht geklappt. Bitte noch einmal."
                }
            },
            onDone = { model.screen = Screen.Pages }, onBack = model::back,
        )
        Screen.Pages -> PagesScreen(
            model.pages, model.kind, onKind = { model.kind = it },
            onUp = { model.move(it, it - 1) }, onDown = { model.move(it, it + 1) },
            onRetake = { model.screen = Screen.Camera(it) }, onDelete = model::deletePage,
            onAdd = openCamera, onRead = model::read, onBack = model::back, note = model.note,
            removed = model.removed, onUndo = model::undoDeletion, onUndoExpired = model::expireDeletion,
        )
        is Screen.Working -> WorkingScreen(s.done, s.total)
        is Screen.Result -> {
            val (texts, kind) = remember(s.scan) { ScanModel.load(s.scan) }
            val pdf = remember(s.scan) { model.pdfOf(s.scan) }
            val all = texts.joinToString("\n\n") { it.text.trim() }
            ResultScreen(
                texts, kind, (pdf?.length() ?: 0) / 1024,
                onSharePdf = { pdf?.let { share(context, it, "application/pdf") } },
                onShareText = { shareText(context, all) },
                onShareCsv = {
                    val f = File(s.scan, pdf?.nameWithoutExtension.orEmpty().ifEmpty { "Liste" } + ".csv")
                    f.writeText("\uFEFF" + ListCsv.csv(all), Charsets.UTF_8)
                    share(context, f, "text/csv")
                },
                onCopy = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Scan", all))
                    Toast.makeText(context, "Text kopiert", Toast.LENGTH_SHORT).show()
                },
                onDelete = { model.deleteScan(s.scan) }, onBack = model::back,
                onFields = { model.screen = Screen.Fields(s.scan) },
            )
        }
        is Screen.Fields -> {
            val (texts, kind) = remember(s.scan) { ScanModel.load(s.scan) }
            FieldsScreen(
                text = texts.joinToString("\n") { it.text }, pages = texts.size,
                handwriting = texts.any { it.looksHandwritten }, firstPage = remember(s.scan) { model.firstPage(s.scan) },
                initialArt = if (kind == Kind.LISTE) ScannerHandover.Art.KUNDEN else ScannerHandover.Art.BELEG,
                status = model.handoverStatus, kontor = remember { de.chc.scanner.core.Handover.kontorAvailable(context) },
                onTake = { model.take(context, s.scan, it) }, onBack = model::back,
            )
        }
        Screen.Licenses -> {
            val text = remember { context.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }
            LicensesScreen(text, onBack = model::back)
        }
    }
}

private fun share(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Teilen"))
}

private fun shareText(context: Context, text: String) {
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Text teilen"))
}

