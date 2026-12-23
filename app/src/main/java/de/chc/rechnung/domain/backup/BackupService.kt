package de.chc.rechnung.domain.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import de.chc.rechnung.BuildConfig
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Creating, writing and restoring backups.
 *
 * A backup always contains everything: the database file, all settings and the
 * app's own files (scans of imported invoices, Vordruck photos). It is written
 *  1. as a local copy in app-private storage (last [LOCAL_KEEP] kept) — protects
 *     against mistakes, not against losing the phone, and
 *  2. to the target the user picked (a folder: last [TARGET_KEEP] kept; or one
 *     file that is overwritten — e.g. on Google Drive, which keeps old versions).
 *
 * Restoring REPLACES all data (no merging — merging two data sets could create
 * duplicate invoice numbers). Before that a safety copy of the current data is
 * stored locally, and the invoice counter never goes backwards.
 */
object BackupService {
    const val DB_NAME = "rechnungen.db"
    const val LOCAL_DIR = "backups"
    const val LOCAL_KEEP = 5
    /** Copies on the device beyond the newest two are only kept up to this size, so photos don't fill the phone. */
    const val LOCAL_BUDGET = 500L * 1024 * 1024
    /** App-private folder for work in progress; emptied when the app starts. */
    const val STAGING_DIR = "restore_tmp"
    private const val SPACE_RESERVE = 20L * 1024 * 1024
    const val TARGET_KEEP = 10
    const val FILE_PREFIX = "RechnungsApp_Backup_"
    const val SAFETY_PREFIX = "Sicherheitskopie_vor_Wiederherstellung_"
    const val MANUAL_MARK = "_manuell"
    const val AUTO_MARK = "_auto"

    /** Label for a local copy (721, test finding #4). Files from before 721 cannot tell, so they are just "Sicherung". */
    fun label(fileName: String): String = when {
        fileName.startsWith(SAFETY_PREFIX) -> "Sicherheitskopie vor Wiederherstellung"
        fileName.contains(MANUAL_MARK) -> "Manuelle Sicherung"
        fileName.contains(AUTO_MARK) -> "Automatische Sicherung"
        else -> "Sicherung"
    }

    /** Top-level entries of filesDir that are never part of a backup. */
    private val SKIP_TOP_LEVEL = setOf("datastore", LOCAL_DIR, STAGING_DIR, PcExport.CACHE_DIR, "profileInstalled", "profileinstaller_profileWrittenFor_lastUpdateTime.dat")

    private val mutex = Mutex()
    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    // ------------------------------------------------------------- work folder and free space

    private fun newStaging(context: Context): File = File(File(context.filesDir, STAGING_DIR), java.util.UUID.randomUUID().toString()).apply { mkdirs() }

    /**
     * Leftovers of an interrupted run (they can hold an opened backup). Called when the app starts, before anything uses the
     * files: a restore that was cut off before the database was exchanged gets the old files back.
     */
    fun clearStaging(context: Context) {
        runCatching {
            for (work in File(context.filesDir, STAGING_DIR).listFiles().orEmpty()) {
                if (File(work, OLD).exists()) putBack(context.filesDir, work) else work.deleteRecursively()
            }
            localDir(context).listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    private fun requireSpace(dir: File, bytes: Long) {
        val needed = bytes + SPACE_RESERVE
        if (dir.usableSpace < needed) error(
            "Auf dem Gerät ist zu wenig Speicher frei (nötig sind etwa ${needed / (1024 * 1024)} MB). Bitte schaffen Sie Platz und versuchen Sie es erneut.")
    }

    private const val OUT_OF_MEMORY = "Der Arbeitsspeicher reicht gerade nicht aus. Bitte schließen Sie andere Apps, starten Sie das Gerät neu und versuchen Sie es erneut."

    // ------------------------------------------------------------- collect

    /** The state right now. The database is copied aside, files are read later from where they are. Close it when done. */
    suspend fun collect(app: RechnungApp): BackupContents = withContext(Dispatchers.IO) {
        // „Gesamtsicherung“ (design §5): after the move, Kontor's Belege mirror is refreshed first, so the backup holds
        // the current receipts of the Belege app.
        de.chc.rechnung.verbund.BelegeMirror.refresh(app)
        // The same for Zeiten (S, Z #39 (c)): the backup holds the current projects and hours of the Zeiten app.
        de.chc.rechnung.verbund.ZeitenMirror.refresh(app)
        val db = app.database
        // Write everything from the WAL into the main file, so copying that one file is complete.
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val live = app.getDatabasePath(DB_NAME)
        requireSpace(app.filesDir, live.length())
        val staging = newStaging(app)
        val snapshot = File(staging, "db")
        try { live.copyTo(snapshot) } catch (e: Exception) { staging.deleteRecursively(); throw e }

        val settings = app.settingsRepository.settingsFlow.first()
        val invoices = db.invoiceDao().observeAll().first()
        val finalized = invoices.filter { it.status != InvoiceStatus.DRAFT && !it.isImported }
        val manifest = BackupManifest(
            formatVersion = BackupArchive.FORMAT_VERSION,
            createdAt = LocalDateTime.now().withNano(0).toString(),
            appVersion = BuildConfig.VERSION_NAME,
            dbVersion = db.openHelper.readableDatabase.version,
            customers = db.customerDao().observeAll().first().size,
            invoices = invoices.size,
            finalizedInvoices = finalized.size,
            lastInvoiceNumber = finalized.lastIssued()?.invoiceNumber,
            nextInvoiceSequence = settings.nextInvoiceSequence,
            nextInvoiceYear = settings.numberSequenceYear
        )
        BackupContents(
            manifest = manifest,
            database = FileBlob(snapshot),
            settingsJson = app.settingsRepository.exportRaw().toString(),
            files = collectFiles(app.filesDir),
            readableJson = runCatching { BackupManager.buildBackupJson(app) }.getOrNull(),
            staging = staging
        )
    }

    private fun collectFiles(root: File): Map<String, BackupBlob> {
        val out = sortedMapOf<String, BackupBlob>()
        root.listFiles()?.filter { it.name !in SKIP_TOP_LEVEL }?.forEach { top ->
            top.walkTopDown().filter { it.isFile }.forEach { f ->
                out[f.relativeTo(root).invariantSeparatorsPath] = FileBlob(f)
            }
        }
        return out
    }

    /**
     * Reads the finished backup back and checks it really holds the data (0.7.1): every entry must have the content that
     * was written ([written], from [BackupArchive.writeFile]). Returns a problem description, or null when it is complete.
     */
    fun verify(contents: BackupContents, file: File, password: String?, written: Map<String, String>): String? {
        val header = "SQLite format 3".toByteArray()
        val start = contents.database.open().use { s -> ByteArray(header.size).also { s.read(it) } }
        if (contents.database.size < 1024 || !start.contentEquals(header)) {
            return "Sicherung unvollständig: Die Datenbank konnte nicht gelesen werden. Bitte die App neu starten und erneut sichern."
        }
        val back = runCatching { BackupArchive.openFile(file, password).use { BackupArchive.hashes(it) } }.getOrNull()
            ?: return "Sicherung unvollständig: Die Datei lässt sich nicht wieder öffnen. Bitte erneut sichern."
        if (BackupArchive.ENTRY_DATABASE !in back || back != written) return "Sicherung unvollständig: In der Datei fehlen Daten. Bitte erneut sichern."
        return null
    }

    /** Writes and checks a backup file. It gets its [file] name only when it is complete. */
    fun writeChecked(contents: BackupContents, file: File, password: String?, extra: Map<String, BackupBlob> = emptyMap()) {
        val dir = file.absoluteFile.parentFile!!.apply { mkdirs() }
        requireSpace(dir, contents.totalSize + extra.values.sumOf { it.size })
        val part = File(dir, file.name + ".part")
        try {
            val written = BackupArchive.writeFile(contents, part, password, extra)
            // An empty or unreadable backup must never pass silently (it happened once in 0.6.1).
            verify(contents, part, password, written)?.let { error(it) }
            if (!part.renameTo(file)) { part.copyTo(file, overwrite = true) }
        } finally { part.delete() }
    }

    /**
     * 721 (test finding #4): the name says whether the backup was started by the user ("_manuell") or by the schedule
     * ("_auto"); older files carry neither. The date stays right after the prefix, so sorting by name still sorts by time.
     */
    fun fileName(encrypted: Boolean, now: LocalDateTime = LocalDateTime.now(), manual: Boolean? = null): String =
        FILE_PREFIX + now.format(nameFmt) + (when (manual) { true -> MANUAL_MARK; false -> AUTO_MARK; null -> "" }) + if (encrypted) ".rabk" else ".zip"

    fun mimeType(fileName: String): String = if (fileName.endsWith(".zip")) "application/zip" else "application/octet-stream"

    // ------------------------------------------------------------- run

    sealed class RunResult {
        data object Unchanged : RunResult()
        data class Done(val fileName: String, val target: String?) : RunResult()
        data class Failed(val message: String) : RunResult()
    }

    /**
     * One backup run. Without [force] nothing is written when the data is
     * unchanged since the last successful run (daily automatic backup).
     */
    suspend fun run(app: RechnungApp, force: Boolean, manual: Boolean = force): RunResult = mutex.withLock {
        val config = BackupConfig(app)
        val now = System.currentTimeMillis()
        var opened: BackupContents? = null
        try {
            val contents = collect(app).also { opened = it }
            val hash = withContext(Dispatchers.IO) { BackupArchive.fingerprint(contents) }
            if (!force && hash == config.lastHash) {
                config.recordUnchanged(now)
                return@withLock RunResult.Unchanged
            }
            // 727 (review H4): fail closed – a password that was set but cannot be read never leads to an
            // unencrypted copy outside the device. The local copy (app-private, like the database itself) is kept.
            if (config.passwordUnreadable) {
                val name = fileName(encrypted = false, manual = manual)
                withContext(Dispatchers.IO) { saveLocal(app, name, contents, null) }
                val msg = "Das Backup-Passwort kann auf diesem Gerät nicht mehr gelesen werden. Auf das Sicherungsziel wurde deshalb nichts geschrieben " +
                    "(keine unverschlüsselte Kopie außerhalb des Geräts). Lokale Kopie wurde gespeichert. Bitte unter Datensicherung das Passwort neu festlegen."
                config.recordError(msg, now)
                de.chc.rechnung.domain.ExportLog.record(app, "Datensicherung angehalten", "Passwort nicht lesbar – nur lokale Kopie $name")
                return@withLock RunResult.Failed(msg)
            }
            val password = config.password
            val name = fileName(encrypted = password != null, manual = manual)
            val saved = withContext(Dispatchers.IO) { saveLocal(app, name, contents, password) }
            val target = config.targetUri
            val kind = config.targetKind
            if (target != null && kind != null) {
                try {
                    withContext(Dispatchers.IO) { writeToTarget(app, kind, target, name, saved) }
                } catch (e: Exception) {
                    val msg = "Backup-Ziel nicht erreichbar (${e.message ?: e.javaClass.simpleName}). Lokale Kopie wurde gespeichert."
                    config.recordError(msg, now)
                    return@withLock RunResult.Failed(msg)
                }
            }
            config.recordSuccess(hash, now, name)
            de.chc.rechnung.domain.ExportLog.record(app, "Datensicherung", name + (if (target != null) " → " + config.targetLabel else " (nur auf diesem Gerät)"), saved)
            RunResult.Done(name, if (target != null) config.targetLabel else null)
        } catch (e: Exception) {
            val msg = "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}"
            config.recordError(msg, now)
            RunResult.Failed(msg)
        } catch (e: OutOfMemoryError) {
            val msg = "Backup fehlgeschlagen: $OUT_OF_MEMORY"
            config.recordError(msg, now)
            RunResult.Failed(msg)
        } finally {
            opened?.close()
        }
    }

    fun localDir(context: Context): File = File(context.filesDir, LOCAL_DIR).apply { mkdirs() }

    private fun saveLocal(context: Context, name: String, contents: BackupContents, password: String?): File {
        val file = File(localDir(context), name)
        writeChecked(contents, file, password)
        prune(localDir(context).listFiles()?.filter { it.name.startsWith(FILE_PREFIX) && !it.name.endsWith(".part") }.orEmpty(), LOCAL_KEEP)
        return file
    }

    /** Keeps the newest [keep] files; beyond the newest two only while they fit into [budget]. */
    internal fun prune(files: List<File>, keep: Int, budget: Long = LOCAL_BUDGET) {
        var total = 0L
        files.sortedByDescending { it.name }.forEachIndexed { i, f ->
            total += f.length()
            if (i >= keep || (i >= 2 && total > budget)) f.delete()
        }
    }

    /** Local backups and safety copies, newest first. */
    fun listLocalBackups(context: Context): List<File> =
        localDir(context).listFiles()?.filter { it.isFile && !it.name.endsWith(".part") && (it.name.startsWith(FILE_PREFIX) || it.name.startsWith(SAFETY_PREFIX)) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()

    private fun writeToTarget(context: Context, kind: BackupConfig.TargetKind, uri: Uri, name: String, source: File) {
        val resolver = context.contentResolver
        when (kind) {
            BackupConfig.TargetKind.FILE -> {
                val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() ?: resolver.openOutputStream(uri, "w")
                (out ?: error("Datei kann nicht geschrieben werden")).use { out2 -> source.inputStream().use { it.copyTo(out2) } }
            }
            BackupConfig.TargetKind.FOLDER -> {
                val dir = DocumentFile.fromTreeUri(context, uri) ?: error("Ordner nicht gefunden")
                if (!dir.canWrite()) error("keine Schreibberechtigung für den Ordner")
                val file = dir.createFile(mimeType(name), name) ?: error("Datei konnte nicht angelegt werden")
                try {
                    (resolver.openOutputStream(file.uri, "w") ?: error("Datei kann nicht geschrieben werden")).use { out -> source.inputStream().use { it.copyTo(out) } }
                } catch (e: Exception) {
                    // Half a file must not look like a backup, nor push a good one out of the last ten.
                    runCatching { file.delete() }
                    throw e
                }
                val ours = dir.listFiles().filter { f ->
                    val n = f.name.orEmpty()
                    n.startsWith(FILE_PREFIX) && (n.endsWith(".zip") || n.endsWith(".rabk"))
                }
                ours.sortedByDescending { it.name.orEmpty() }.drop(TARGET_KEEP).forEach { it.delete() }
            }
        }
    }

    /** Display name of a picked folder or file, for the settings screen. */
    fun describeTarget(context: Context, kind: BackupConfig.TargetKind, uri: Uri): String = runCatching {
        when (kind) {
            BackupConfig.TargetKind.FOLDER -> DocumentFile.fromTreeUri(context, uri)?.name
            BackupConfig.TargetKind.FILE -> context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()

    // ------------------------------------------------------------- restore

    sealed class Inspection {
        data object NeedsPassword : Inspection()
        data object WrongPassword : Inspection()
        data class Invalid(val message: String) : Inspection()
        data class Ok(val contents: BackupContents) : Inspection()
    }

    /** Copies a picked file into the work folder, so it is fetched only once (cloud). Null: cannot be read. */
    suspend fun receive(app: RechnungApp, open: () -> java.io.InputStream?): File? = withContext(Dispatchers.IO) {
        val dir = newStaging(app)
        try {
            val file = File(dir, "incoming")
            val limit = dir.usableSpace - SPACE_RESERVE
            var size = 0L
            (open() ?: return@withContext null.also { dir.deleteRecursively() }).use { input ->
                file.outputStream().use { out -> input.forEachChunk { b, n -> size += n; if (size > limit) requireSpace(dir, size); out.write(b, 0, n) } }
            }
            file
        } catch (e: Exception) { dir.deleteRecursively(); throw e }
    }

    /** Deletes a file from [receive]; a local backup is left alone. */
    fun discard(app: RechnungApp, file: File) {
        val root = File(app.filesDir, STAGING_DIR)
        if (file.parentFile?.parentFile == root) file.parentFile?.deleteRecursively()
    }

    /** Opens a backup file. The content of an [Inspection.Ok] lies in the work folder until it is restored or closed. */
    fun inspect(app: RechnungApp, file: File, password: String?): Inspection {
        if (BackupArchive.looksLikeLegacyJson(BackupArchive.head(file, 64))) {
            return Inspection.Invalid(
                "Das ist eine JSON-Sicherung aus einer älteren App-Version (bis 0.4.0). Diese Dateien sind nur eine " +
                    "lesbare Kopie und können nicht automatisch wiederhergestellt werden. Wiederherstellen geht mit " +
                    "Backups ab Version 0.5.0 (.zip oder .rabk)."
            )
        }
        if (BackupArchive.formOf(file) != BackupArchive.Form.PLAIN && password.isNullOrEmpty()) return Inspection.NeedsPassword
        val staging = newStaging(app)
        return try {
            Inspection.Ok(BackupArchive.openFile(file, password).use { BackupArchive.read(it, staging) })
        } catch (e: BackupArchive.WrongPasswordException) {
            staging.deleteRecursively(); Inspection.WrongPassword
        } catch (e: OutOfMemoryError) {
            staging.deleteRecursively(); Inspection.Invalid(OUT_OF_MEMORY)
        } catch (e: Exception) {
            staging.deleteRecursively(); Inspection.Invalid(e.message ?: "Die Datei ist kein Backup der Rechnungs-App.")
        }
    }

    /** What is on the device right now — compared with the backup before restoring. */
    suspend fun currentManifest(app: RechnungApp): BackupManifest = withContext(Dispatchers.IO) {
        val db = app.database
        val invoices = db.invoiceDao().observeAll().first()
        val finalized = invoices.filter { it.status != InvoiceStatus.DRAFT && !it.isImported }
        BackupManifest(
            formatVersion = BackupArchive.FORMAT_VERSION,
            createdAt = LocalDateTime.now().withNano(0).toString(),
            appVersion = BuildConfig.VERSION_NAME,
            dbVersion = db.openHelper.readableDatabase.version,
            customers = db.customerDao().observeAll().first().size,
            invoices = invoices.size,
            finalizedInvoices = finalized.size,
            lastInvoiceNumber = finalized.lastIssued()?.invoiceNumber,
            nextInvoiceSequence = app.settingsRepository.currentCounter().second,
            nextInvoiceYear = app.settingsRepository.currentCounter().first
        )
    }

    /** Can this app version open the backup's database? (Room migrates older ones, not newer ones.) */
    fun isCompatible(app: RechnungApp, manifest: BackupManifest): Boolean =
        manifest.dbVersion <= app.database.openHelper.readableDatabase.version

    /**
     * Replaces all data with [contents]. Afterwards the database is closed —
     * the caller must restart the app process (see ui RestartHelper).
     * Returns the name of the safety copy made beforehand.
     */
    suspend fun restore(app: RechnungApp, contents: BackupContents): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            // 0. 729 (review M1): check the backup's database in a side file before anything is changed.
            val dbFile = app.getDatabasePath(DB_NAME)
            dbFile.parentFile?.mkdirs()
            val staged = File(dbFile.parentFile, "$DB_NAME.restore")
            for (suffix in listOf("", "-wal", "-shm", "-journal")) File(staged.path + suffix).delete()
            requireSpace(app.filesDir, contents.database.size)
            contents.database.open().use { input -> staged.outputStream().use { input.copyTo(it) } }
            try {
                verifyAndClean(app, staged)
            } catch (e: Exception) {
                for (suffix in listOf("", "-wal", "-shm", "-journal")) File(staged.path + suffix).delete()
                throw e
            }
            fixFilePaths(staged, app.filesDir)

            // 1. Safety copy of the current state (local, unencrypted, app-private).
            // Never over an existing one: after two restores in a row the first copy is the one with the real data (C5).
            val stamp = SAFETY_PREFIX + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"))
            val safetyName = generateSequence(1) { it + 1 }.map { if (it == 1) "$stamp.zip" else "${stamp}_$it.zip" }.first { !File(localDir(app), it).exists() }
            try {
                collect(app).use { writeChecked(it, File(localDir(app), safetyName), null) }
            } catch (e: Exception) { staged.delete(); throw e }
            prune(localDir(app).listFiles()?.filter { it.name.startsWith(SAFETY_PREFIX) && !it.name.endsWith(".part") }.orEmpty(), 3)

            // 2. App files, before settings and database: this is the step that could still fail, and it can be undone.
            val work = replaceFiles(app, contents)
            try {

            // 3. Settings — but the invoice counter never goes back, and a go-live that already
            // happened on this device survives restoring an older (pre-go-live) backup.
            val (yearBefore, nextBefore) = app.settingsRepository.currentCounter()
            val wasLive = app.settingsRepository.isMarked(de.chc.rechnung.domain.PracticeData.ECHTSTART_FLAG)
            // 727 (review M2): the number series belongs to this device, like the device id – never taken from a backup.
            // Otherwise a second device restoring the main device's backup would issue the main device's numbers twice.
            val seriesBefore = app.settingsRepository.settingsFlow.first().numberSeriesCode
            app.settingsRepository.importRaw(JSONObject(contents.settingsJson))
            val seriesInBackup = app.settingsRepository.settingsFlow.first().numberSeriesCode
            if (seriesInBackup != seriesBefore) {
                app.settingsRepository.setNumberSeries(seriesBefore)
                // The backup's counter belongs to the other series: keep this device's own.
                app.settingsRepository.resetCounter()
                de.chc.rechnung.domain.ExportLog.record(app, "Nummernkreis beibehalten",
                    "Sicherung stammt aus Nummernkreis „${seriesInBackup.ifBlank { "Hauptgerät" }}“, dieses Gerät bleibt bei „${seriesBefore.ifBlank { "Hauptgerät" }}“")
            }
            if (yearBefore > 0) app.settingsRepository.ensureCounterAtLeast(yearBefore, nextBefore)
            if (wasLive) app.settingsRepository.markOnce(de.chc.rechnung.domain.PracticeData.ECHTSTART_FLAG)
            // 734 (D5): recurring drafts for periods before today may already have been billed in the lost data.
            app.settingsRepository.setUiChoice(de.chc.rechnung.domain.RecurringInvoices.RESTORED_ON_KEY, java.time.LocalDate.now().toString())

            // Cached PC PDFs belong to the old data (ids could now name other documents).
            PcExport.clearCache(app)

            // 4. Database file: the checked copy replaces the old one by a rename (one step, no half-written file).
            de.chc.rechnung.data.AppDatabase.closeAndReset()
            for (suffix in listOf("", "-wal", "-shm", "-journal")) File(dbFile.path + suffix).delete()
            for (suffix in listOf("-wal", "-shm", "-journal")) File(staged.path + suffix).delete()
            if (!staged.renameTo(dbFile)) { staged.copyTo(dbFile, overwrite = true); staged.delete() }
            } catch (e: Exception) { putBack(app.filesDir, work); throw e }
            work.deleteRecursively()
            de.chc.rechnung.domain.ExportLog.record(app, "Wiederherstellung", "Sicherung vom ${contents.manifest.createdAt}, vorher Sicherheitskopie $safetyName")
            contents.close()
            safetyName
        }
    }

    /**
     * Puts the backup's files in place of ours: everything is laid out ready first, then folders are only renamed. Ours wait
     * in the returned work folder until the whole restore is through ([putBack] otherwise, also at the next start after a
     * crash). The export log (ExportLog.DIR) always stays ours.
     */
    private fun replaceFiles(app: RechnungApp, contents: BackupContents): File {
        val root = app.filesDir
        val work = newStaging(app)
        try {
            val fresh = File(work, "new").apply { mkdirs() }
            requireSpace(root, contents.files.values.filter { !contents.owns(it) }.sumOf { it.size })
            for ((path, blob) in contents.files) {
                if (!isOurs(path.substringBefore('/'))) continue
                val target = File(fresh, path)
                if (!target.canonicalPath.startsWith(fresh.canonicalPath + File.separator)) continue
                target.parentFile?.mkdirs()
                if (contents.owns(blob) && (blob as FileBlob).file.renameTo(target)) continue
                blob.open().use { input -> target.outputStream().use { input.copyTo(it) } }
            }
            val old = File(work, OLD).apply { mkdirs() }
            for (f in ourFiles(root)) check(f.renameTo(File(old, f.name))) { "„${f.name}“ konnte nicht verschoben werden" }
            check(File(work, PLACING).createNewFile())
            for (f in fresh.listFiles().orEmpty()) check(f.renameTo(File(root, f.name))) { "„${f.name}“ konnte nicht abgelegt werden" }
            return work
        } catch (e: Exception) {
            putBack(root, work)
            throw e
        }
    }

    private const val OLD = "old"
    /** Exists once all our files are in [OLD]: from then on, what lies in filesDir comes from the backup. */
    private const val PLACING = "placing"

    private fun isOurs(topLevel: String) = topLevel !in SKIP_TOP_LEVEL && topLevel != de.chc.rechnung.domain.ExportLog.DIR
    private fun ourFiles(root: File): List<File> = root.listFiles()?.filter { isOurs(it.name) }.orEmpty()

    /** Undoes [replaceFiles], whether it got half way or all the way. The work folder only goes when all are back. */
    private fun putBack(root: File, work: File) {
        if (File(work, PLACING).exists()) ourFiles(root).forEach { it.deleteRecursively() }
        val back = File(work, OLD).listFiles().orEmpty().map { it.renameTo(File(root, it.name)) }.all { it }
        if (back) work.deleteRecursively()
    }

    private fun BackupContents.owns(blob: BackupBlob): Boolean = staging != null && blob is FileBlob && blob.file.parentFile == staging

    /**
     * 729 (review M1): a backup's database is only accepted when SQLite finds it intact, it is not from a newer app
     * version, and (same version) its schema identity matches this app's. Triggers and views are dropped – the app
     * creates its own (change stamps, GoBD guards) on every open, so nothing planted in an edited backup survives.
     */
    private fun verifyAndClean(app: RechnungApp, staged: File) {
        val live = app.database.openHelper.readableDatabase
        val ourVersion = live.version
        val ourIdentity = runCatching {
            live.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
        val db = try {
            SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READWRITE)
        } catch (e: Exception) {
            throw BackupArchive.InvalidBackupException("Die Datenbank in der Sicherung lässt sich nicht öffnen. Es wurde nichts verändert.")
        }
        db.use {
            val integrity = runCatching { it.rawQuery("PRAGMA integrity_check", null).use { c -> if (c.moveToFirst()) c.getString(0) else "" } }.getOrDefault("")
            if (integrity != "ok") throw BackupArchive.InvalidBackupException("Die Datenbank in der Sicherung ist beschädigt. Es wurde nichts verändert.")
            if (it.version > ourVersion) throw BackupArchive.InvalidBackupException(
                "Die Sicherung stammt aus einer neueren App-Version. Bitte zuerst die App aktualisieren. Es wurde nichts verändert.")
            if (it.version == ourVersion && ourIdentity != null) {
                val theirs = runCatching {
                    it.rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()
                if (theirs != ourIdentity) throw BackupArchive.InvalidBackupException(
                    "Die Datenbank in der Sicherung passt nicht zu dieser App-Version. Es wurde nichts verändert.")
            }
            val extras = mutableListOf<Pair<String, String>>()
            it.rawQuery("SELECT type, name FROM sqlite_master WHERE type IN ('trigger', 'view')", null).use { c ->
                while (c.moveToNext()) extras += c.getString(0) to c.getString(1)
            }
            for ((type, name) in extras) it.execSQL("DROP ${type.uppercase()} IF EXISTS `${name.replace("`", "``")}`")
        }
    }

    /**
     * Stored file paths are absolute. On another phone (or another Android
     * user) the app's files folder can have a different path — point them to
     * this device's folder.
     */
    private fun fixFilePaths(dbFile: File, filesDir: File) {
        val db = runCatching { SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE) }.getOrNull() ?: return
        try {
            for ((table, column) in listOf("invoices" to "attachmentPath", "invoice_templates" to "backgroundImagePath")) {
                runCatching {
                    val updates = mutableListOf<Pair<Long, String>>()
                    db.rawQuery("SELECT id, $column FROM $table WHERE $column IS NOT NULL", null).use { c ->
                        while (c.moveToNext()) {
                            val old = c.getString(1)
                            val relative = old.substringAfter("/files/", "")
                            if (relative.isNotEmpty()) {
                                val fixed = File(filesDir, relative).path
                                if (fixed != old) updates += c.getLong(0) to fixed
                            }
                        }
                    }
                    for ((id, path) in updates) db.execSQL("UPDATE $table SET $column = ? WHERE id = ?", arrayOf<Any>(path, id))
                }
            }
        } finally {
            db.close()
        }
    }
}

/** The most recently issued invoice: highest year + running number, older-format numbers by id. */
private fun List<de.chc.rechnung.data.Invoice>.lastIssued() =
    maxWithOrNull(compareBy({ it.invoiceYear ?: 0 }, { it.invoiceSeq ?: 0 }, { it.id }))
