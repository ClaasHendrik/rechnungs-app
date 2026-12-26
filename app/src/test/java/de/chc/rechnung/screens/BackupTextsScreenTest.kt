package de.chc.rechnung.screens

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.safety.TestDocuments
import de.chc.rechnung.ui.screens.BackupProvider
import de.chc.rechnung.ui.screens.BackupScreen
import de.chc.rechnung.ui.screens.BackupWizardScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDateTime

/** 772: what the backup page and the assistant say about copies, sizes and the cloud. Pictures with SHOTS=<folder>. */
abstract class BackupTexts(private val name: String, override val systemFontScale: Float) : ScreenWalk() {
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)
    private val folder: Uri get() = DocumentsContract.buildTreeDocumentUri(TestDocuments.AUTHORITY, TestDocuments.ROOT)
    private val oneFile: Uri get() = DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, "Kontor_Backup.zip")
    private val hour = 60L * 60 * 1000

    @Before fun place() {
        AppDatabase.closeAndReset(); seedCustomer()
        TestDocuments.newAddress = false; TestDocuments.size = { it.length() }
        TestDocuments.root = File(app.cacheDir, "place").apply { deleteRecursively(); mkdirs(); File(this, "Kontor_Backup.zip").writeText("") }
        Robolectric.buildContentProvider(TestDocuments::class.java).create(TestDocuments.AUTHORITY)
        app.getSharedPreferences(BackupConfig.PREFS_NAME, 0).edit().clear().commit()
        local.listFiles()!!.forEach { it.delete() }
    }
    private fun picture(what: String) { System.getenv("SHOTS")?.let { captureScreenRoboImage("$it/" + name + "_" + what + ".png") } }
    /** The system's window for choosing a place answers at once. */
    private val picker = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                dispatchResult(requestCode, if (contract is androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree) folder else oneFile)
            }
        }
    }
    private fun page() = show { BackupScreen(onBack = {}) }
    private fun show(what: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { RechnungTheme { what() } } }
        compose.waitForIdle()
    }
    private fun says(text: String, count: Int = 1) {
        if (count > 0) { waitFor(hasText(text, substring = true)); scrollTo(compose.onAllNodes(hasText(text, substring = true))[0]) }
        assertEquals(text, count, compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size)
    }
    private fun cloud(p: BackupProvider = BackupProvider.GOOGLE_DRIVE) {
        if (p.kind == BackupConfig.TargetKind.FILE) config.setTarget(p.kind, oneFile, "TEST Datei") else config.setTarget(p.kind, folder, "TEST Ordner")
        config.provider = p.name
    }
    private fun run(at: Long, force: Boolean = false) = runBlocking { BackupService.run(app, force, now = at) }
    private val uploading = "Gesichert und an Ihre Cloud-App übergeben. Sie lädt die Datei hoch, sobald Internet da ist, oft nur im WLAN."
    private val uploaded = "Ob die Datei schon hochgeladen ist, zeigt Ihre Cloud-App."

    @Test fun pageAfterAnEveningWithoutAChange() {
        cloud(); val now = System.currentTimeMillis()
        assertEquals(true, run(now - 25 * hour) is BackupService.RunResult.Done); assertEquals(BackupService.RunResult.Unchanged, run(now - hour))
        page(); says("Bis dahin hatte sich nichts geändert."); says("Zuletzt geprüft: "); says(uploaded); says("spätestens alle 30 Tage")
        scrollTo(compose.onAllNodes(hasText("Letzte Sicherung: ", substring = true))[0]); picture("seite")
    }
    @Test fun pageAfterABackupInAFolder() {
        cloud(BackupProvider.DEVICE); run(System.currentTimeMillis(), force = true)
        page(); says("Letzte Sicherung: "); says("Zuletzt geprüft", 0); says(uploaded, 0)
        says("mindestens die letzten 10 Sicherungen bleiben dort."); says("dort bleiben mindestens die letzten 10")
    }
    @Test fun byHandIntoTheCloud() { cloud(); page(); press(button("Jetzt sichern")); says(uploading); picture("gesichert") }
    @Test fun byHandIntoAFolder() { cloud(BackupProvider.DEVICE); page(); press(button("Jetzt sichern")); says("→ TEST Ordner"); says(uploading, 0) }
    /** A target picked on the page: the cloud chosen earlier in the assistant no longer counts. */
    @Test fun otherTargetOnThePage() {
        cloud(); config.password = "TEST-Passwort-1234"; page(); press(button("In einem Ordner speichern …"))
        waitDb { config.targetKind == BackupConfig.TargetKind.FOLDER }; assertEquals(null, config.provider)
        press(button("Jetzt sichern")); says("Gesichert: RechnungsApp_Backup"); says(uploading, 0); says(uploaded, 0)
    }

    @Test fun listOfCopies() {
        val t = LocalDateTime.now().withHour(9).withMinute(4)
        fun put(name: String, size: Long) = RandomAccessFile(File(local, name), "rw").use { it.setLength(size) }
        val byHand = BackupService.fileName(false, t, manual = true)
        put(byHand, 85_504); put(byHand.replace(".zip", "_2.zip"), 1); put(BackupService.fileName(false, t.minusDays(1), manual = false), 12_687_770)
        put(BackupService.SAFETY_PREFIX + "2026-12-20_090403.zip", 1024 * 1024 - 1)
        page(); says("84 kB"); says("· 1 kB"); says("12,1 MB"); says("1023 kB"); says("Manuelle Sicherung (2)"); says("Manuelle Sicherung", 2)
        says("Automatische Sicherung (", 0); says("Sicherheitskopie vor Wiederherstellung (", 0)
        scrollTo(compose.onAllNodes(hasText("12,1 MB", substring = true))[0]); picture("liste")
    }

    private fun assistant(p: BackupProvider) {
        show { BackupWizardScreen(onDone = {}) }
        press(row(p.label)); press(button("Weiter"))
        if (p.packageName != null) press(button("Sie ist installiert – trotzdem weiter"))
        press(button("Ohne Passwort")); if (p.isCloud) press(dialogButton("Trotzdem ohne"))
    }
    private fun toTheEnd(begins: String, cloud: Boolean = true) {
        press(button("Auswahlfenster öffnen")); press(button("Test-Sicherung starten")); press(button("Weiter"))
        says("die mit „$begins“ beginnt"); says(notYet, if (cloud) 1 else 0); picture("assistent_" + begins); press(button("Ja, ich sehe sie")); says("spätestens alle 30 Tage"); says("Noch nicht da?", 0)
    }
    private val notYet = "Noch nicht da? Manche Cloud-Apps laden nur über WLAN hoch. Dann kommt die Sicherung an, sobald Ihr Handy im WLAN ist."
    @Test fun assistantGoogleDrive() { assistant(BackupProvider.GOOGLE_DRIVE); says("„Meine Ablage“"); toTheEnd("Kontor_Backup") }
    @Test fun assistantDropbox() { assistant(BackupProvider.DROPBOX); says("Einen Ordner öffnen, z. B. einen neuen Ordner „Kontor“."); says("Meine Ablage", 0); toTheEnd("Kontor_Backup") }
    @Test fun assistantOneDrive() { assistant(BackupProvider.ONEDRIVE); says("Dort bleiben mindestens die letzten 10 Sicherungen."); toTheEnd("RechnungsApp_Backup") }
    @Test fun assistantMemoryCard() { assistant(BackupProvider.DEVICE); toTheEnd("RechnungsApp_Backup", cloud = false) }
}
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class BackupTextsPhone100Test : BackupTexts("phone_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class BackupTextsPhone200Test : BackupTexts("phone_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class BackupTextsTablet100Test : BackupTexts("tablet_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class BackupTextsTablet200Test : BackupTexts("tablet_200", 2f)
