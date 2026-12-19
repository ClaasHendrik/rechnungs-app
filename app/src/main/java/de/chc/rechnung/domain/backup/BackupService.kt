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
    private val SKIP_TOP_LEVEL = setOf("datastore", LOCAL_DIR, "restore_tmp", PcExport.CACHE_DIR, "profileInstalled", "profileinstaller_profileWrittenFor_lastUpdateTime.dat")

    private val mutex = Mutex()
    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    // ------------------------------------------------------------- collect

    suspend fun collect(app: RechnungApp): BackupContents = withContext(Dispatchers.IO) {
        // „Gesamtsicherung“ (design §5): after the move, Kontor's Belege mirror is refreshed first, so the backup holds
        // the current receipts of the Belege app.
        de.chc.rechnung.verbund.BelegeMirror.refresh(app)
        // The same for Zeiten (S, Z #39 (c)): the backup holds the current projects and hours of the Zeiten app.
        de.chc.rechnung.verbund.ZeitenMirror.refresh(app)
        val db = app.database
        // Write everything from the WAL into the main file, so copying that one file is complete.
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val dbBytes = app.getDatabasePath(DB_NAME).readBytes()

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
            database = dbBytes,
            settingsJson = app.settingsRepository.exportRaw().toString(),
            files = collectFiles(app.filesDir),
            readableJson = runCatching { BackupManager.buildBackupJson(app) }.getOrNull()
        )
    }

    private fun collectFiles(root: File): Map<String, ByteArray> {
        val out = sortedMapOf<String, ByteArray>()
        root.listFiles()?.filter { it.name !in SKIP_TOP_LEVEL }?.forEach { top ->
            top.walkTopDown().filter { it.isFile }.forEach { f ->
                out[f.relativeTo(root).invariantSeparatorsPath] = f.readBytes()
            }
        }
        return out
    }

    /**
     * Reads the finished backup back and checks it really holds the data (0.7.1). Returns a
     * problem description, or null when the backup is complete.
     */
    fun verify(contents: BackupContents, bytes: ByteArray, password: String?): String? {
        val header = "SQLite format 3".toByteArray()
        if (contents.database.size < 1024 || !contents.database.copyOfRange(0, header.size).contentEquals(header)) {
            return "Sicherung unvollständig: Die Datenbank konnte nicht gelesen werden. Bitte die App neu starten und erneut sichern."
        }
        val back = runCatching { BackupArchive.read(if (password.isNullOrEmpty()) bytes else BackupArchive.decrypt(bytes, password)) }.getOrNull()
            ?: return "Sicherung unvollständig: Die Datei lässt sich nicht wieder öffnen. Bitte erneut sichern."
        if (!back.database.contentEquals(contents.database)) return "Sicherung unvollständig: Die Datenbank fehlt in der Datei. Bitte erneut sichern."
        return null
    }

    /**
     * 721 (test finding #4): the name says whether the backup was started by the user ("_manuell") or by the schedule
     * ("_auto"); older files carry neither. The date stays right after the prefix, so sorting by name still sorts by time.
     */
    fun fileName(encrypted: Boolean, now: LocalDateTime = LocalDateTime.now(), manual: Boolean? = null): String =
        FILE_PREFIX + now.format(nameFmt) + (when (manual) { true -> MANUAL_MARK; false -> AUTO_MARK; null -> "" }) + if (encrypted) ".rabk" else ".zip"

    fun mimeType(fileName: String): String = if (fileName.endsWith(".zip")) "application/zip" else "application/octet-stream"

    /** The bytes as they are stored (encrypted if a password is set). */
    fun encode(contents: BackupContents, password: String?): ByteArray {
        val zip = BackupArchive.write(contents)
        return if (password.isNullOrEmpty()) zip else BackupArchive.encrypt(zip, password)
    }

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
        try {
            val contents = collect(app)
            val hash = BackupArchive.fingerprint(contents)
            if (!force && hash == config.lastHash) {
                config.recordUnchanged(now)
                return@withLock RunResult.Unchanged
            }
            // 727 (review H4): fail closed – a password that was set but cannot be read never leads to an
            // unencrypted copy outside the device. The local copy (app-private, like the database itself) is kept.
            if (config.passwordUnreadable) {
                val name = fileName(encrypted = false, manual = manual)
                val bytes = encode(contents, null)
                verify(contents, bytes, null)?.let { problem -> throw IllegalStateException(problem) }
                withContext(Dispatchers.IO) { saveLocal(app, name, bytes) }
                val msg = "Das Backup-Passwort kann auf diesem Gerät nicht mehr gelesen werden. Auf das Sicherungsziel wurde deshalb nichts geschrieben " +
                    "(keine unverschlüsselte Kopie außerhalb des Geräts). Lokale Kopie wurde gespeichert. Bitte unter Datensicherung das Passwort neu festlegen."
                config.recordError(msg, now)
                de.chc.rechnung.domain.ExportLog.record(app, "Datensicherung angehalten", "Passwort nicht lesbar – nur lokale Kopie $name")
                return@withLock RunResult.Failed(msg)
            }
            val password = config.password
            val name = fileName(encrypted = password != null, manual = manual)
            val bytes = encode(contents, password)
            // 0.7.1: an empty or unreadable backup must never pass silently (it happened once in 0.6.1).
            verify(contents, bytes, password)?.let { problem -> throw IllegalStateException(problem) }
            withContext(Dispatchers.IO) { saveLocal(app, name, bytes) }
            val target = config.targetUri
            val kind = config.targetKind
            if (target != null && kind != null) {
                try {
                    withContext(Dispatchers.IO) { writeToTarget(app, kind, target, name, bytes) }
                } catch (e: Exception) {
                    val msg = "Backup-Ziel nicht erreichbar (${e.message ?: e.javaClass.simpleName}). Lokale Kopie wurde gespeichert."
                    config.recordError(msg, now)
                    return@withLock RunResult.Failed(msg)
                }
            }
            config.recordSuccess(hash, now, name)
            de.chc.rechnung.domain.ExportLog.record(app, "Datensicherung", name + (if (target != null) " → " + config.targetLabel else " (nur auf diesem Gerät)"), bytes)
            RunResult.Done(name, if (target != null) config.targetLabel else null)
        } catch (e: Exception) {
            val msg = "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}"
            config.recordError(msg, now)
            RunResult.Failed(msg)
        }
    }

    fun localDir(context: Context): File = File(context.filesDir, LOCAL_DIR).apply { mkdirs() }

    private fun saveLocal(context: Context, name: String, bytes: ByteArray) {
        File(localDir(context), name).writeBytes(bytes)
        prune(localDir(context).listFiles()?.filter { it.name.startsWith(FILE_PREFIX) }.orEmpty(), LOCAL_KEEP)
    }

    private fun prune(files: List<File>, keep: Int) {
        files.sortedByDescending { it.name }.drop(keep).forEach { it.delete() }
    }

    /** Local backups and safety copies, newest first. */
    fun listLocalBackups(context: Context): List<File> =
        localDir(context).listFiles()?.filter { it.isFile && (it.name.startsWith(FILE_PREFIX) || it.name.startsWith(SAFETY_PREFIX)) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()

    private fun writeToTarget(context: Context, kind: BackupConfig.TargetKind, uri: Uri, name: String, bytes: ByteArray) {
        val resolver = context.contentResolver
        when (kind) {
            BackupConfig.TargetKind.FILE -> {
                val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() ?: resolver.openOutputStream(uri, "w")
                (out ?: error("Datei kann nicht geschrieben werden")).use { it.write(bytes) }
            }
            BackupConfig.TargetKind.FOLDER -> {
                val dir = DocumentFile.fromTreeUri(context, uri) ?: error("Ordner nicht gefunden")
                if (!dir.canWrite()) error("keine Schreibberechtigung für den Ordner")
                val file = dir.createFile(mimeType(name), name) ?: error("Datei konnte nicht angelegt werden")
                (resolver.openOutputStream(file.uri, "w") ?: error("Datei kann nicht geschrieben werden")).use { it.write(bytes) }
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

    fun inspect(bytes: ByteArray, password: String?): Inspection {
        if (BackupArchive.looksLikeLegacyJson(bytes)) {
            return Inspection.Invalid(
                "Das ist eine JSON-Sicherung aus einer älteren App-Version (bis 0.4.0). Diese Dateien sind nur eine " +
                    "lesbare Kopie und können nicht automatisch wiederhergestellt werden. Wiederherstellen geht mit " +
                    "Backups ab Version 0.5.0 (.zip oder .rabk)."
            )
        }
        val zip = if (BackupArchive.isEncrypted(bytes)) {
            if (password.isNullOrEmpty()) return Inspection.NeedsPassword
            try {
                BackupArchive.decrypt(bytes, password)
            } catch (e: BackupArchive.WrongPasswordException) {
                return Inspection.WrongPassword
            } catch (e: Exception) {
                return Inspection.Invalid(e.message ?: "Backup-Datei beschädigt.")
            }
        } else bytes
        return try {
            Inspection.Ok(BackupArchive.read(zip))
        } catch (e: Exception) {
            Inspection.Invalid(e.message ?: "Die Datei ist kein Backup der Rechnungs-App.")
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
            staged.writeBytes(contents.database)
            try {
                verifyAndClean(app, staged)
            } catch (e: Exception) {
                for (suffix in listOf("", "-wal", "-shm", "-journal")) File(staged.path + suffix).delete()
                throw e
            }
            fixFilePaths(staged, app.filesDir)

            // 1. Safety copy of the current state (local, unencrypted, app-private).
            val safetyName = SAFETY_PREFIX + LocalDateTime.now().format(nameFmt) + ".zip"
            File(localDir(app), safetyName).writeBytes(BackupArchive.write(collect(app)))
            prune(localDir(app).listFiles()?.filter { it.name.startsWith(SAFETY_PREFIX) }.orEmpty(), 3)

            // 2. Settings — but the invoice counter never goes back, and a go-live that already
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

            // 3. App files: remove ours, write the backup's.
            // The export log (ExportLog.DIR) is never replaced by an older copy from a backup.
            app.filesDir.listFiles()?.filter { it.name !in SKIP_TOP_LEVEL && it.name != de.chc.rechnung.domain.ExportLog.DIR }?.forEach { it.deleteRecursively() }
            // Cached PC PDFs belong to the old data (ids could now name other documents).
            PcExport.clearCache(app)
            for ((path, data) in contents.files) {
                if (path.startsWith(de.chc.rechnung.domain.ExportLog.DIR + "/")) continue
                val target = File(app.filesDir, path)
                if (!target.canonicalPath.startsWith(app.filesDir.canonicalPath + File.separator)) continue
                target.parentFile?.mkdirs()
                target.writeBytes(data)
            }

            // 4. Database file: the checked copy replaces the old one by a rename (one step, no half-written file).
            de.chc.rechnung.data.AppDatabase.closeAndReset()
            for (suffix in listOf("", "-wal", "-shm", "-journal")) File(dbFile.path + suffix).delete()
            for (suffix in listOf("-wal", "-shm", "-journal")) File(staged.path + suffix).delete()
            if (!staged.renameTo(dbFile)) { staged.copyTo(dbFile, overwrite = true); staged.delete() }
            de.chc.rechnung.domain.ExportLog.record(app, "Wiederherstellung", "Sicherung vom ${contents.manifest.createdAt}, vorher Sicherheitskopie $safetyName")
            safetyName
        }
    }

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
