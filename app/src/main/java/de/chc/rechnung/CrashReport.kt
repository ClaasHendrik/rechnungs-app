package de.chc.rechnung

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 724 (decision A, Claas 10.12.2026): local crash report instead of adb/logcat for testers.
 *
 * An uncaught exception is written to a file in the app's private storage before the
 * default handler closes the app. On the next start a dialog offers to share it (the
 * user picks Telegram, e-mail, … in the share sheet). Nothing leaves the device unless the
 * user does that: no INTERNET permission, no automatic upload (D-8).
 *
 * The report holds the stack trace plus app/Android version and device model. Exception
 * messages can contain entered text (e.g. a customer name in a validation message), so
 * the dialog shows the full text before sharing.
 */
object CrashReport {
    private const val DIR = "crash"
    private const val FILE = "last.txt"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    internal fun write(context: Context, thread: Thread, error: Throwable) {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val text = buildString {
            appendLine("Kontor Fehlerbericht")
            appendLine("Zeit: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")))
            appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Gerät: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(sw.toString().take(60_000))
        }
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        File(dir, FILE).writeText(text)
    }

    fun pending(context: Context): String? =
        runCatching { File(File(context.filesDir, DIR), FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(File(context.filesDir, DIR), FILE).delete() }
    }

    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kontor Fehlerbericht")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Fehlerbericht teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Shown once after a crash; "Später" keeps the report for the next start, the other two buttons remove it. */
@Composable
internal fun CrashReportDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReport.pending(context)) }
    var showText by remember { mutableStateOf(false) }
    val text = report ?: return
    AlertDialog(
        onDismissRequest = { report = null },
        title = { Text("Die App wurde unerwartet beendet") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Das tut uns leid. Ihre Daten sind nicht betroffen – gespeichert ist, was vor dem Absturz gespeichert war.\n\n" +
                        "Ein Fehlerbericht hilft, die Ursache zu finden. Er enthält technische Angaben (App-Version, Android-Version, Gerät, " +
                        "Fehlerstelle im Programm). Sie entscheiden, ob und wohin Sie ihn senden – z. B. per Telegram oder E-Mail."
                )
                TextButton(onClick = { showText = !showText }) { Text(if (showText) "Bericht ausblenden" else "Bericht ansehen") }
                if (showText) Text(text, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { CrashReport.share(context, text) }
                CrashReport.clear(context); report = null
            }) { Text("Fehlerbericht teilen") }
        },
        dismissButton = {
            Column {
                TextButton(onClick = { CrashReport.clear(context); report = null }) { Text("Verwerfen") }
                TextButton(onClick = { report = null }) { Text("Später") }
            }
        },
        ownWidth = false,
    )
}
