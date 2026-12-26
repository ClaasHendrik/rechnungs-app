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
    private var inPicker: Uri? = null
    private val picker = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                dispatchResult(requestCode, inPicker ?: if (contract is androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree) folder else oneFile)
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

    // ---- a new target: nothing lies there until the first copy is written ----
    private val none = "Am neuen Speicherort liegt noch keine Sicherung."
    /** Another place than the first, at the same fake storage. */
    private fun second() = DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, "Zweite.zip").also { File(TestDocuments.root, "Zweite.zip").writeText("") }

    @Test fun newTargetWithoutACopy() {
        cloud(BackupProvider.DEVICE); config.password = "TEST-Passwort-1234"; val now = System.currentTimeMillis()
        run(now - 25 * hour); assertEquals(BackupService.RunResult.Unchanged, run(now - hour))
        page(); says("Letzte Sicherung: "); says("Zuletzt geprüft: "); says(none, 0)
        press(button("Als Datei speichern (auch Cloud) …")); waitDb { config.targetKind == BackupConfig.TargetKind.FILE }
        says(none); says("Letzte Sicherung: ", 0); says("Zuletzt geprüft: ", 0); says("Noch keine Sicherung erstellt.", 0)
        scrollTo(compose.onAllNodes(hasText(none, substring = true))[0]); picture("neuer_ort")
        press(button("Jetzt sichern")); says("Letzte Sicherung: "); says(none, 0)
    }
    /** What decides is where the last copy really went. */
    @Test fun whereTheLastCopyWent() {
        fun empty() = config.nothingAtTarget
        run(1); assertEquals("only on the device, no target", false, empty())
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST eins"); assertEquals(true, empty())
        config.setTarget(BackupConfig.TargetKind.FILE, DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, "fehlt/x.zip"), "TEST weg")
        assertEquals(true, run(2, force = true) is BackupService.RunResult.Failed); assertEquals("failed", true, empty())
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST eins"); assertEquals(true, run(3, force = true) is BackupService.RunResult.Done); assertEquals(false, empty())
        config.password = "TEST-Passwort-1234"; assertEquals("another password is no other place", false, empty())
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST eins"); assertEquals("the same place chosen again", false, empty())
        val two = second(); config.setTarget(BackupConfig.TargetKind.FILE, two, "TEST zwei"); assertEquals(true, empty())
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST eins"); assertEquals("back again, nothing written in between", false, empty())
        config.clearTarget(); assertEquals(false, empty()); config.setTarget(BackupConfig.TargetKind.FILE, two, "TEST zwei"); assertEquals("removed, then a new one", true, empty())
    }
    /** The target is changed while a backup runs: that copy lies in the old place. */
    @Test fun changedDuringARun() {
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST eins"); val began = config.setupVersion
        config.setTarget(BackupConfig.TargetKind.FILE, second(), "TEST zwei")
        config.recordSuccess("x", 5, "TEST.zip", savedTo = oneFile, startedWith = began); assertEquals(true, config.nothingAtTarget)
    }
    /** Up to 771 nobody noted where the copy went: no alarm after the update, but a new target counts from then on. */
    @Test fun afterTheUpdate() {
        fun old() = app.getSharedPreferences(BackupConfig.PREFS_NAME, 0).edit().clear().putString("targetKind", "FILE").putString("targetUri", "$oneFile").putString("targetLabel", "TEST").putLong("lastSuccessAt", 5).commit()
        old(); assertEquals(false, config.nothingAtTarget)
        config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST"); assertEquals("the same one", false, config.nothingAtTarget)
        config.setTarget(BackupConfig.TargetKind.FILE, second(), "TEST"); assertEquals(true, config.nothingAtTarget)
        old(); config.clearTarget(); config.setTarget(BackupConfig.TargetKind.FILE, second(), "TEST"); assertEquals(true, config.nothingAtTarget)
        old(); config.clearTarget(); config.setTarget(BackupConfig.TargetKind.FILE, oneFile, "TEST"); assertEquals(false, config.nothingAtTarget)
    }

    // ---- a cloud chosen in the assistant, but a place on the device picked in Android's window ----
    private fun onTheDevice(p: BackupProvider = BackupProvider.GOOGLE_DRIVE): Uri {
        val own = "com.android.externalstorage.documents"; Robolectric.buildContentProvider(TestDocuments::class.java).create(own)
        val u = if (p.kind == BackupConfig.TargetKind.FILE) DocumentsContract.buildDocumentUri(own, "Kontor_Backup.zip") else DocumentsContract.buildTreeDocumentUri(own, TestDocuments.ROOT)
        config.setTarget(p.kind, u, "TEST Ort"); config.provider = p.name; return u
    }
    private val inCloud = "Ihre Sicherung geht ohne Passwort in die Cloud."
    @Test fun aFileOnTheDevice() {
        onTheDevice(); page(); says(inCloud, 0); press(button("Jetzt sichern")); says("→ TEST Ort"); says("Letzte Sicherung: ")
        for (t in listOf(uploading, uploaded, inCloud)) says(t, 0); picture("auf_dem_geraet")
    }
    @Test fun aFolderOnTheDevice() { onTheDevice(BackupProvider.ONEDRIVE); page(); press(button("Jetzt sichern")); says("→ TEST Ort"); for (t in listOf(uploading, uploaded, inCloud)) says(t, 0) }
    @Test fun whatIsTheDevicesOwn() {
        fun cloudNamed(uri: String) = config.run { setTarget(BackupConfig.TargetKind.FILE, Uri.parse(uri), "TEST"); provider = "GOOGLE_DRIVE"; de.chc.rechnung.ui.screens.isKnownCloud(this) }
        for (own in listOf("com.android.externalstorage.documents/document/primary%3AKontor.zip", "com.android.externalstorage.documents/tree/1A2B-3C4D%3A", "com.android.providers.downloads.documents/document/5",
            "com.android.providers.media.documents/document/5")) assertEquals(own, false, cloudNamed("content://$own"))
        assertEquals(false, cloudNamed("file:///sdcard/Kontor.zip"))
        for (app in listOf("com.google.android.apps.docs.storage/document/5", "org.nextcloud.documents/document/5", "com.microsoft.skydrive.content/document/5")) assertEquals(app, true, cloudNamed("content://$app"))
    }
    @Test fun assistantWithAPlaceOnTheDevice() {
        inPicker = onTheDevice()
        assistant(BackupProvider.GOOGLE_DRIVE); press(button("Auswahlfenster öffnen")); press(button("Test-Sicherung starten")); press(button("Weiter"))
        says(notYet, 0); says("Sehen Sie die Datei auf dem Datenträger?"); press(button("Nein")); says("Stimmt der Ordner?"); says("Cloud", 0); picture("assistent_auf_dem_geraet")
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
