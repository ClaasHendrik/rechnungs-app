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
import kotlinx.coroutines.runBlocking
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
 *  1. as a local copy in app-private storage (what stays: [BackupTidy]) — protects
 *     against mistakes, not against losing the phone, and
 *  2. to the target the user picked (a folder: same rule with [TARGET_KEEP]; or one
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
    /** The newest copy of each of the last days stays as well: at most 9 copies on the device and usually 14 in a folder. */
    private const val KEEP_DAYS = 5
    private const val SAFETY_KEEP = 3
    /** Without any change a new backup is written after this time at the latest. */
    private const val RENEW_DAYS = 30
    private const val LOG_DONE = "Datensicherung"
    private const val LOG_HELD = "Datensicherung angehalten"
    /** What a backup writes into the log about itself. */
    internal val LOG_ACTIONS = setOf(LOG_DONE, LOG_HELD)
    /** Older copies on the device are only kept up to this size, so photos don't fill the phone. */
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
    } + Regex("_(\\d{1,3})\\.").find(fileName)?.let { " (${it.groupValues[1]})" }.orEmpty() // a second one in the same minute

    fun sizeText(bytes: Long): String = if (bytes >= 1024 * 1024) "%.1f MB".format(java.util.Locale.GERMANY, bytes / 1024.0 / 1024.0)
        else "${((bytes + 1023) / 1024).coerceAtMost(1023)} kB"

    /** Top-level entries of filesDir that are never part of a backup. */
    // 773: „damaged“ holds set-aside files: never in a backup, never touched by a restore.
    private val SKIP_TOP_LEVEL = setOf("datastore", "damaged", LOCAL_DIR, STAGING_DIR, PcExport.CACHE_DIR, "profileInstalled", "profileinstaller_profileWrittenFor_lastUpdateTime.dat")

    private val mutex = Mutex()
    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    // ------------------------------------------------------------- work folder and free space

    private fun newStaging(context: Context): File = File(File(context.filesDir, STAGING_DIR), java.util.UUID.randomUUID().toString()).apply { mkdirs() }

    /**
     * Leftovers of an interrupted run (they can hold an opened backup). Called when the app starts, before anything uses the
     * files: a restore that was cut off before the database was exchanged gets the old files back.
     */
    fun clearStaging(app: RechnungApp) {
        runCatching {
            val waiting = stagedDatabase(app)
            for (work in File(app.filesDir, STAGING_DIR).listFiles().orEmpty()) {
                // The new database waits beside ours until the exchange. Files placed and nothing waiting any more: it went through.
                val done = File(work, PLACING).exists() && !waiting.exists()
                if (!done && (File(work, OLD).exists() || File(work, SETTINGS).exists())) runBlocking { putBack(app, work) } else work.deleteRecursively()
            }
            // Not while something could not be put back: the next start tries again.
            if (File(app.filesDir, STAGING_DIR).listFiles().isNullOrEmpty()) {
                deleteDatabaseFiles(waiting)
                deleteDatabaseFiles(File(waiting.path + TRIAL))
            }
            localDir(app).listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    /** The backup's database, checked and ready; it exists only until it takes the place of ours. */
    private fun stagedDatabase(app: RechnungApp) = File(app.getDatabasePath(DB_NAME).parentFile, "$DB_NAME.restore")
    private const val TRIAL = ".trial"

    private fun deleteDatabaseFiles(db: File) { for (suffix in listOf("", "-wal", "-shm", "-journal")) File(db.path + suffix).delete() }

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
        val live = app.getDatabasePath(DB_NAME)
        requireSpace(app.filesDir, 2 * (live.length() + File(live.path + "-wal").length()))
        val staging = newStaging(app)
        val snapshot = File(staging, "db")
        try { copyDatabase(db.openHelper.writableDatabase, live, snapshot) } catch (e: Exception) { staging.deleteRecursively(); throw e }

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

    /**
     * A complete copy of the running database (safety review 23.12.). The checkpoint alone is not enough: while something is
     * still reading, SQLite leaves the newest changes in the -wal file, and a copy of the main file would silently be old. So
     * writing is held back for the moment of copying, the -wal is taken along and worked into the copy, and the row counts
     * are compared at the end.
     */
    private fun copyDatabase(db: androidx.sqlite.db.SupportSQLiteDatabase, live: File, snapshot: File) {
        // Usually empties the -wal, so there is nothing left to work in.
        db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val wal = File(live.path + "-wal")
        val walCopy = File(snapshot.path + "-wal")
        val expected: List<Long>
        db.beginTransactionNonExclusive()
        try {
            expected = COUNTED.map { t -> db.query("SELECT COUNT(*) FROM $t").use { c -> c.moveToFirst(); c.getLong(0) } }
            live.copyTo(snapshot)
            if (wal.length() > 0) wal.copyTo(walCopy)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        if (walCopy.exists()) SQLiteDatabase.openDatabase(snapshot.path, null, SQLiteDatabase.OPEN_READWRITE).use { c ->
            c.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }
        // Counted in a second copy: opening a database can change the file, and an unchanged backup must stay the same.
        val probe = File(snapshot.path + "-probe")
        try {
            snapshot.copyTo(probe, overwrite = true)
            val found = SQLiteDatabase.openDatabase(probe.path, null, SQLiteDatabase.OPEN_READWRITE).use { c ->
                COUNTED.map { t -> c.rawQuery("SELECT COUNT(*) FROM $t", null).use { it.moveToFirst(); it.getLong(0) } }
            }
            if (found != expected) error("Sicherung unvollständig: Die neuesten Daten fehlen in der Kopie. Bitte erneut sichern.")
        } finally { SQLiteDatabase.deleteDatabase(probe) }
        for (suffix in listOf("-wal", "-shm", "-journal")) File(snapshot.path + suffix).delete()
    }

    /** Tables every version of our database has: counted after copying, required when restoring. */
    private val COUNTED = listOf("customers", "products", "invoices", "invoice_line_items")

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

    /**
     * 772: a second backup in the same minute gets „_2“ and does not replace the first, which may be the one from before
     * „Übungsdaten löschen“. The number goes after the last one given, not into a gap: so the newer name also sorts as newer.
     */
    internal fun freeName(context: Context, name: String): String {
        val stem = name.substringBeforeLast('.')
        val same = Regex(Regex.escape(stem) + "(?:_(\\d+))?\\.(?:zip|rabk)")
        val last = localDir(context).list().orEmpty().mapNotNull { same.matchEntire(it) }.maxOfOrNull { it.groupValues[1].toIntOrNull() ?: 1 } ?: return name
        return "${stem}_${last + 1}.${name.substringAfterLast('.')}"
    }

    fun mimeType(fileName: String): String = if (fileName.endsWith(".zip")) "application/zip" else "application/octet-stream"

    // ------------------------------------------------------------- run

    sealed class RunResult {
        data object Unchanged : RunResult()
        data class Done(val fileName: String, val target: String?) : RunResult()
        data class Failed(val message: String) : RunResult()
    }

    /**
     * One backup run. Without [force] nothing is written when the data is unchanged since the last successful run and that
     * backup is still there, on the device and at the target (daily automatic backup).
     */
    suspend fun run(app: RechnungApp, force: Boolean, manual: Boolean = force, now: Long = System.currentTimeMillis()): RunResult = mutex.withLock {
        val config = BackupConfig(app)
        val setup = config.setupVersion
        var opened: BackupContents? = null
        try {
            val contents = collect(app).also { opened = it }
            val hash = withContext(Dispatchers.IO) { BackupCompare.valueOf(contents, contents.staging!!) }
            // An unreadable password comes first: it is said every time.
            if (!force && !config.passwordUnreadable && hash != null && hash == config.lastHash && withContext(Dispatchers.IO) { lastStillThere(app, config, now) }) {
                config.recordUnchanged(now)
                return@withLock RunResult.Unchanged
            }
            withContext(Dispatchers.IO) { config.forgetComparison() }
            // 727 (review H4): fail closed – a password that was set but cannot be read never leads to an
            // unencrypted copy outside the device. The local copy (app-private, like the database itself) is kept.
            if (config.passwordUnreadable) {
                val name = freeName(app, fileName(encrypted = false, manual = manual))
                withContext(Dispatchers.IO) { saveLocal(app, name, contents, null) }
                val msg = "Das Backup-Passwort kann auf diesem Gerät nicht mehr gelesen werden. Auf das Sicherungsziel wurde deshalb nichts geschrieben " +
                    "(keine unverschlüsselte Kopie außerhalb des Geräts). Lokale Kopie wurde gespeichert. Bitte unter Datensicherung das Passwort neu festlegen."
                config.recordError(msg, now)
                de.chc.rechnung.domain.ExportLog.record(app, LOG_HELD, "Passwort nicht lesbar – nur lokale Kopie $name")
                return@withLock RunResult.Failed(msg)
            }
            val password = config.password
            val name = freeName(app, fileName(encrypted = password != null, manual = manual))
            val saved = withContext(Dispatchers.IO) { saveLocal(app, name, contents, password) }
            val target = config.targetUri
            val kind = config.targetKind
            var placed: Uri? = null
            if (target != null && kind != null) {
                try {
                    placed = withContext(Dispatchers.IO) { writeToTarget(app, kind, target, name, saved) }
                } catch (e: Exception) {
                    // Our own reason says what to do; a refused access (permission withdrawn) comes from the system, so say it here.
                    val why = de.chc.rechnung.ui.components.ownReason(e)
                        ?: "Bitte prüfen Sie den Speicherort oder wählen Sie das Sicherungsziel neu aus."
                    val msg = "Backup-Ziel nicht erreichbar. $why Lokale Kopie wurde gespeichert."
                    config.recordError(msg, now)
                    return@withLock RunResult.Failed(msg)
                }
            }
            config.recordSuccess(hash, now, name, saved.length(), placed, savedTo = target.takeIf { kind != null }, startedWith = setup)
            de.chc.rechnung.domain.ExportLog.record(app, LOG_DONE, name + (if (target != null) " → " + config.targetLabel else " (nur auf diesem Gerät)"), saved)
            RunResult.Done(name, if (target != null) config.targetLabel else null)
        } catch (e: Exception) {
            val msg = de.chc.rechnung.ui.components.failureText(e, "Backup fehlgeschlagen", "Backup fehlgeschlagen. Bitte versuchen Sie es noch einmal.")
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

    /**
     * The last backup lies on the device and at the target, whole as far as the storage says, and is not too old. If in
     * doubt no: then a new one is written, and a lost permission is noticed the same evening.
     */
    private fun lastStillThere(context: Context, config: BackupConfig, now: Long): Boolean = runCatching {
        val last = config.last
        // The next planned run could be too late for the 30 days. A date in the future: the clock was ahead.
        val nextRun = if (config.frequency == BackupConfig.Frequency.WEEKLY) 7 else 1
        val age = now - last.at
        if (age < 0 || age > (RENEW_DAYS - nextRun) * DAY + DAY / 2) return false
        if (last.size <= 0 || last.fileName.isEmpty() || File(localDir(context), last.fileName).length() != last.size) return false
        val target = config.targetUri ?: return true
        when (config.targetKind ?: return false) {
            // Another phone can write the same file: only with the right size.
            BackupConfig.TargetKind.FILE -> DocumentFile.fromSingleUri(context, target)?.let { sizeOf(context, it) } == last.size
            BackupConfig.TargetKind.FOLDER -> {
                val all = DocumentFile.fromTreeUri(context, target)?.listFiles().orEmpty()
                val same = all.firstOrNull { it.uri == last.targetFile }
                // The address of a file can change in a cloud, the name stays; but another phone can use the same name.
                if (same != null) sizeOf(context, same).let { it == null || it == last.size }
                else all.any { it.name == last.fileName && sizeOf(context, it) == last.size }
            }
        }
    }.getOrDefault(false)
    private const val DAY = 24L * 60 * 60 * 1000

    fun localDir(context: Context): File = File(context.filesDir, LOCAL_DIR).apply { mkdirs() }

    private fun saveLocal(context: Context, name: String, contents: BackupContents, password: String?): File {
        val file = File(localDir(context), name)
        writeChecked(contents, file, password)
        tidyLocal(context, file, FILE_PREFIX, LOCAL_KEEP, KEEP_DAYS)
        return file
    }

    private fun tidyLocal(context: Context, written: File, prefix: String, newest: Int, days: Int) =
        BackupTidy.toDelete(localDir(context).listFiles()?.filter { it.isFile }.orEmpty(), written, prefix, newest, days, LOCAL_BUDGET, { it.name }, { it.length() })
            .forEach { if (it.path != written.path) it.delete() }

    /** Local backups and safety copies, newest first. */
    fun listLocalBackups(context: Context): List<File> =
        localDir(context).listFiles()?.filter { it.isFile && !it.name.endsWith(".part") && (it.name.startsWith(FILE_PREFIX) || it.name.startsWith(SAFETY_PREFIX)) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()

    /** Returns the address of the new file in a folder. */
    private fun writeToTarget(context: Context, kind: BackupConfig.TargetKind, uri: Uri, name: String, source: File): Uri? = source.inputStream().use { input ->
        // The copy is open before the target is touched: opening the target empties it, and it can hold the only other backup.
        val resolver = context.contentResolver
        when (kind) {
            BackupConfig.TargetKind.FILE -> {
                val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() ?: resolver.openOutputStream(uri, "w")
                (out ?: throw de.chc.rechnung.ui.components.Refusal("Die Datei lässt sich nicht beschreiben. Bitte wählen Sie das Sicherungsziel neu aus.")).use { input.copyTo(it) }
                null
            }
            BackupConfig.TargetKind.FOLDER -> {
                val dir = DocumentFile.fromTreeUri(context, uri) ?: throw de.chc.rechnung.ui.components.Refusal("Der Ordner wurde nicht gefunden. Bitte wählen Sie das Sicherungsziel neu aus.")
                if (!dir.canWrite()) throw de.chc.rechnung.ui.components.Refusal("Für den Ordner fehlt die Schreibberechtigung. Bitte wählen Sie das Sicherungsziel neu aus.")
                val file = dir.createFile(mimeType(name), name) ?: throw de.chc.rechnung.ui.components.Refusal("In dem Ordner lässt sich keine Datei anlegen. Bitte wählen Sie das Sicherungsziel neu aus.")
                try {
                    (resolver.openOutputStream(file.uri, "w") ?: throw de.chc.rechnung.ui.components.Refusal("Die Datei lässt sich nicht beschreiben. Bitte wählen Sie das Sicherungsziel neu aus.")).use { input.copyTo(it) }
                } catch (e: Exception) {
                    // Half a file must not look like a backup, nor push a good one out of the last ten.
                    runCatching { file.delete() }
                    throw e
                }
                // The new file stays whatever its name says. The storage may have named it differently.
                val all = dir.listFiles().distinctBy { it.uri } // some storages list a file twice
                val new = all.firstOrNull { it.uri == file.uri } ?: (file.name ?: name).let { n -> all.firstOrNull { it.name == n } }
                // Not there, or the storage says that only a part of it is: then no older copy goes. (0: many name the size later.)
                if (new == null || (sizeOf(context, new) ?: 0L) in 1 until source.length()) return@use file.uri
                val nameOf = { f: DocumentFile -> if (f === new) name else f.name.orEmpty() }
                val wanted = BackupTidy.toDelete(all, new, FILE_PREFIX, TARGET_KEEP, KEEP_DAYS, null, nameOf) { if (it === new) null else sizeOf(context, it) }
                BackupTidy.net(wanted, all, new, FILE_PREFIX, TARGET_KEEP, name = nameOf)
                    // Never the one just written, nor another file with its name.
                    .forEach { old -> if (old.uri != file.uri && old.uri != new.uri && old.name != new.name) runCatching { old.delete() } }
                new.uri
            }
        }
    }

    /** The size the storage names, null if it names none ([DocumentFile.length] says 0 then). */
    private fun sizeOf(context: Context, file: DocumentFile): Long? = runCatching {
        context.contentResolver.query(file.uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
    }.getOrNull()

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
            staging.deleteRecursively(); Inspection.Invalid((e as? BackupArchive.InvalidBackupException)?.message ?: de.chc.rechnung.ui.components.ownReason(e) ?: "Die Datei ist kein Backup der Rechnungs-App.")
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
            val staged = stagedDatabase(app)
            deleteDatabaseFiles(staged)
            requireSpace(app.filesDir, contents.database.size)
            contents.database.open().use { input -> staged.outputStream().use { input.copyTo(it) } }
            try {
                verifyAndClean(app, staged)
                tryMigrations(app, staged)
            } catch (e: Exception) {
                deleteDatabaseFiles(staged)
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
            tidyLocal(app, File(localDir(app), safetyName), SAFETY_PREFIX, SAFETY_KEEP, days = 0)

            // 2. App files, before settings and database: this is the step that could still fail, and it can be undone.
            val work = try { replaceFiles(app, contents) } catch (e: Exception) { deleteDatabaseFiles(staged); throw e }
            try {

            // 3. Settings — but the invoice counter never goes back, and a go-live that already
            // happened on this device survives restoring an older (pre-go-live) backup.
            val (yearBefore, nextBefore) = app.settingsRepository.currentCounter()
            val wasLive = app.settingsRepository.isMarked(de.chc.rechnung.domain.PracticeData.ECHTSTART_FLAG)
            // 727 (review M2): the number series belongs to this device, like the device id – never taken from a backup.
            // Otherwise a second device restoring the main device's backup would issue the main device's numbers twice.
            // 773: after lost settings this device's series is not known from them: the database tells it, else the backup's stays.
            val before = app.settingsRepository.settingsFlow.first()
            val seriesBefore = if (!before.toConfirm) before.numberSeriesCode else app.invoiceRepository.latestSeries()
            // Ours are kept until the end, so they can be put back like the files.
            File(work, "$SETTINGS.part").let { it.writeText(app.settingsRepository.exportRaw().toString()); check(it.renameTo(File(work, SETTINGS))) }
            app.settingsRepository.importRaw(JSONObject(contents.settingsJson))
            val seriesInBackup = app.settingsRepository.settingsFlow.first().numberSeriesCode
            if (seriesBefore != null && seriesInBackup != seriesBefore) {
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
            // Never a moment without a database: ours is replaced in one step, not deleted before.
            for (db in listOf(dbFile, staged)) for (suffix in listOf("-wal", "-shm", "-journal")) File(db.path + suffix).delete()
            check(staged.renameTo(dbFile)) { "Die Datenbank konnte nicht ausgetauscht werden" }
            } catch (e: Exception) { putBack(app, work); deleteDatabaseFiles(staged); throw e }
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
    private suspend fun replaceFiles(app: RechnungApp, contents: BackupContents): File {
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
            putBack(app, work)
            throw e
        }
    }

    private const val OLD = "old"
    /** Exists once all our files are in [OLD]: from then on, what lies in filesDir comes from the backup. */
    private const val PLACING = "placing"
    /** Our settings from before the restore. */
    private const val SETTINGS = "settings.json"

    private fun isOurs(topLevel: String) = topLevel !in SKIP_TOP_LEVEL && topLevel != de.chc.rechnung.domain.ExportLog.DIR
    private fun ourFiles(root: File): List<File> = root.listFiles()?.filter { isOurs(it.name) }.orEmpty()

    /** Undoes [replaceFiles] and the settings, whether it got half way or all the way. The work folder only goes when all are back. */
    private suspend fun putBack(app: RechnungApp, work: File) {
        val root = app.filesDir
        val settings = File(work, SETTINGS)
        if (settings.exists()) app.settingsRepository.importRaw(JSONObject(settings.readText()))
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
            // Safety review 23.12.: a sound SQLite file that is not ours would otherwise leave an empty app behind.
            val tables = it.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }
            if (it.version < 1 || !tables.containsAll(COUNTED)) throw BackupArchive.InvalidBackupException(
                "Die Datenbank in der Sicherung gehört nicht zu Kontor. Es wurde nichts verändert.")
            val extras = mutableListOf<Pair<String, String>>()
            it.rawQuery("SELECT type, name FROM sqlite_master WHERE type IN ('trigger', 'view')", null).use { c ->
                while (c.moveToNext()) extras += c.getString(0) to c.getString(1)
            }
            for ((type, name) in extras) it.execSQL("DROP ${type.uppercase()} IF EXISTS `${name.replace("`", "``")}`")
        }
    }

    /** Opens a throwaway copy the way the app will after the restart: an update that fails must fail now, not at every start. */
    private fun tryMigrations(app: RechnungApp, staged: File) {
        requireSpace(app.filesDir, staged.length() * 2)
        val trial = File(staged.path + TRIAL)
        SQLiteDatabase.deleteDatabase(trial)
        try {
            staged.copyTo(trial, overwrite = true)
            de.chc.rechnung.data.AppDatabase.tryOpen(app, trial.name)
        } catch (e: Exception) {
            throw BackupArchive.InvalidBackupException("Die Datenbank in der Sicherung lässt sich mit dieser App-Version nicht öffnen. Es wurde nichts verändert.")
        } finally { SQLiteDatabase.deleteDatabase(trial) }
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
