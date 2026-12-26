package de.chc.rechnung.safety

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.BackupTidy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * A storage place as other apps offer it: real files in [root], reached only through Android's document calls. A plain
 * provider, because the test environment asks with a query that Android's own DocumentsProvider no longer answers.
 */
class TestDocuments : ContentProvider() {
    override fun onCreate() = true
    private fun file(uri: Uri) = DocumentsContract.getDocumentId(uri).let { if (it == ROOT) root else File(root, it.removePrefix(FIRST)) }
    private fun document(tree: Uri, id: String) = if (DocumentsContract.isTreeUri(tree)) DocumentsContract.buildDocumentUriUsingTree(tree, id) else DocumentsContract.buildDocumentUri(AUTHORITY, id)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor {
        val c = MatrixCursor(projection!!)
        val files = if (uri.lastPathSegment == "children") root.listFiles()!!.sorted() else listOf(file(uri)).filter { it.exists() && !DocumentsContract.getDocumentId(uri).startsWith(FIRST) }
        for (f in files) c.newRow().add(Document.COLUMN_DOCUMENT_ID, if (f == root) ROOT else f.name).add(Document.COLUMN_DISPLAY_NAME, f.name)
            .add(Document.COLUMN_MIME_TYPE, if (f.isDirectory) Document.MIME_TYPE_DIR else "application/octet-stream")
            .add(Document.COLUMN_SIZE, size(f))
            .add(Document.COLUMN_FLAGS, if (f.isDirectory) Document.FLAG_DIR_SUPPORTS_CREATE else Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE)
        return c
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        @Suppress("DEPRECATION") val uri = extras!!.getParcelable<Uri>("uri")!!
        return when (method) {
            "android:createDocument" -> {
                // As Android's own storage does it: a name that is taken gets a number.
                val wanted = extras.getString(Document.COLUMN_DISPLAY_NAME)!!; val dot = wanted.lastIndexOf('.')
                val name = generateSequence(0) { it + 1 }.map { if (it == 0) wanted else "${wanted.take(dot)} ($it)${wanted.drop(dot)}" }.first { !File(root, it).exists() }
                File(root, name).createNewFile()
                Bundle().apply { putParcelable("uri", document(uri, if (newAddress) FIRST + name else name)) }
            }
            "android:deleteDocument" -> { file(uri).delete(); Bundle() }
            else -> error(method)
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode))
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0

    companion object {
        const val AUTHORITY = "de.chc.rechnung.test.documents"
        const val ROOT = "root"
        lateinit var root: File
        /** A new file can only be written at the address it got first; after that it is listed under another one. */
        var newAddress = false
        /** What the storage says about a file's size; null: nothing. */
        var size: (File) -> Long? = { it.length() }
        private const val FIRST = "first-"
    }
}

/**
 * The phone's clock was ahead and is right again, or it is the hour that comes twice in autumn: the copies on the phone carry
 * a later time than the backup made now. That backup must stay, on the phone and at its target.
 */
@RunWith(AndroidJUnit4::class)
class BackupWrongClockTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    @Before fun place() {
        AppDatabase.closeAndReset() // each test has its own files folder
        TestDocuments.newAddress = false; TestDocuments.size = { it.length() }
        TestDocuments.root = File(app.cacheDir, "place").apply { deleteRecursively(); mkdirs() }
        Robolectric.buildContentProvider(TestDocuments::class.java).create(TestDocuments.AUTHORITY)
        config.clearTarget()
        local.listFiles()!!.forEach { it.delete() }
        runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Neueste Daten")) }
    }

    private fun name(at: LocalDateTime) = BackupService.fileName(encrypted = false, now = at, manual = true)
    private fun inYears(n: Int, dir: File) = (1..n).map { File(dir, "${BackupService.FILE_PREFIX}2099-01-%02d_2100_auto.zip".format(it)).apply { writeText("TEST $it") }.name }
    private fun rightClock(n: Int, dir: File) = (1..n).map { File(dir, name(LocalDateTime.now().minusDays(it.toLong()))).apply { writeText("TEST $it") }.name }
    /** Five copies by hand between 2:10 and 2:50, then the clock goes back and it is 2:05 again. */
    private fun repeatedHour(dir: File) = (1..5).map { File(dir, name(LocalDateTime.now().plusMinutes(it * 10L))).apply { writeText("TEST $it") }.name }

    private fun toFolder() =
        config.setTarget(BackupConfig.TargetKind.FOLDER, DocumentsContract.buildTreeDocumentUri(TestDocuments.AUTHORITY, TestDocuments.ROOT), "TEST Ordner")
    private fun toFile(): File {
        val good = File(TestDocuments.root, "Kontor_Backup.zip").apply { writeText("TEST die gute Sicherung von gestern") }
        config.setTarget(BackupConfig.TargetKind.FILE, DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, good.name), "TEST Datei")
        return good
    }

    private fun backup(): BackupService.RunResult = runBlocking { BackupService.run(app, force = true) }
    private fun names(dir: File) = dir.list()!!.sorted()
    private fun assertWhole(f: File) {
        assertTrue("${f.name} is there, ${names(f.parentFile!!)}", f.exists())
        assertTrue("${f.name} holds the database", BackupArchive.openFile(f, null).use { BackupArchive.ENTRY_DATABASE in BackupArchive.hashes(it) })
    }
    private fun done(r: BackupService.RunResult): String { assertTrue("$r", r is BackupService.RunResult.Done); return (r as BackupService.RunResult.Done).fileName }

    /** What must hold with every clock: the new backup lies on the phone and there are five, no more. */
    private fun checkPhone(prepare: (File) -> List<String>) {
        val old = prepare(local)
        val new = done(backup())
        assertWhole(File(local, new))
        assertEquals((old.sortedDescending().take(4) + new).sorted(), names(local))
    }
    @Test fun phoneClockWasAhead() = checkPhone { inYears(5, it) }
    @Test fun phoneHourThatComesTwice() = checkPhone(::repeatedHour)
    @Test fun phoneRightClock() = checkPhone { rightClock(5, it) }

    private fun checkFolder(prepareLocal: (File) -> List<String>, prepare: (File) -> List<String>) {
        toFolder(); prepareLocal(local)
        val old = prepare(TestDocuments.root)
        val new = done(backup())
        assertWhole(File(TestDocuments.root, new))
        assertEquals((old.sortedDescending().take(9) + new).sorted(), names(TestDocuments.root))
    }
    @Test fun folderClockWasAheadPhoneFull() = checkFolder({ inYears(5, it) }, { inYears(3, it) })
    @Test fun folderClockWasAheadFolderFull() = checkFolder({ emptyList() }, { inYears(10, it) })
    @Test fun folderHourThatComesTwice() = checkFolder(::repeatedHour, ::repeatedHour)
    @Test fun folderRightClock() = checkFolder({ rightClock(5, it) }, { rightClock(10, it) })

    /** The storage gave the new file another name: it is still the one that stays. */
    @Test fun folderNameWasTaken() {
        toFolder(); inYears(9, TestDocuments.root) // in one run at most three go
        val now = LocalDateTime.now()
        val taken = (0L..2L).map { File(TestDocuments.root, name(now.plusMinutes(it))).apply { writeText("TEST alt") }.name }
        val new = done(backup())
        assertTrue(new in taken)
        assertWhole(File(TestDocuments.root, new.removeSuffix(".zip") + " (1).zip"))
        assertEquals(10, names(TestDocuments.root).size)
    }

    /** The storage gave the new file another address after writing, the first one is dead: its name is left. */
    @Test fun folderAddressChanges() {
        TestDocuments.newAddress = true
        checkFolder({ emptyList() }, { inYears(10, it) })
    }

    private fun checkFile(prepare: (File) -> List<String>) {
        val target = toFile(); prepare(local)
        val result = backup()
        assertTrue("the file at the target has ${target.length()} bytes", target.length() > 0)
        val new = done(result)
        assertWhole(target)
        assertArrayEquals(File(local, new).readBytes(), target.readBytes())
    }
    @Test fun fileClockWasAhead() = checkFile { inYears(5, it) }
    @Test fun fileHourThatComesTwice() = checkFile(::repeatedHour)
    @Test fun fileRightClock() = checkFile { rightClock(5, it) }

    /** The copy made before a restore is the only way back to the data being replaced. */
    @Test fun safetyCopyBeforeARestore() {
        val backup = File(app.cacheDir, "TEST.zip").also { f -> runBlocking { BackupService.collect(app).use { BackupService.writeChecked(it, f, null) } } }
        val old = (1..3).map { File(local, "${BackupService.SAFETY_PREFIX}2099-01-0${it}_210000.zip").apply { writeText("TEST $it") }.name }
        val new = runBlocking { BackupService.restore(app, (BackupService.inspect(app, backup, null) as BackupService.Inspection.Ok).contents) }
        assertWhole(File(local, new))
        assertEquals((old.drop(1) + new).sorted(), names(local))
    }

    /** Whatever happens to the copy on the phone: the good file at the target is not emptied for nothing. */
    @Test fun missingCopyLeavesTheTargetAlone() {
        val write = BackupService::class.java.declaredMethods.single { it.name == "writeToTarget" }.apply { isAccessible = true }
        fun write(kind: BackupConfig.TargetKind, uri: Uri) = runCatching { write.invoke(BackupService, app, kind, uri, name(LocalDateTime.now()), File(local, "weg.zip")) }
        val good = toFile(); val before = good.readText()
        assertTrue(write(BackupConfig.TargetKind.FILE, config.targetUri!!).isFailure)
        assertEquals(before, good.readText())
        toFolder(); val list = names(TestDocuments.root)
        assertTrue(write(BackupConfig.TargetKind.FOLDER, config.targetUri!!).isFailure)
        assertEquals(list, names(TestDocuments.root))
    }

    /** The copies made before a restore: with a right clock the same files stay as before 771, whatever lies there. */
    @Test fun rightClockKeepsTheSameFilesAsBefore() {
        val random = Random(771)
        val dir = File(app.cacheDir, "prune")
        repeat(2_000) { round ->
            dir.deleteRecursively(); dir.mkdirs()
            val now = LocalDateTime.of(2026, 12, 25, 21, 4)
            val files = (List(random.nextInt(12)) { now.minusMinutes(random.nextLong(1, 20_000)) } + now)
                .map { File(dir, BackupService.SAFETY_PREFIX + it.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")) + ".zip").apply { writeBytes(ByteArray(random.nextInt(1, 50))) } }.distinct()
            val written = files.last(); val keep = listOf(3, 5).random(random); val budget = random.nextLong(1, 200)
            // The rule up to 770.
            var total = 0L
            val stay = files.sortedByDescending { it.name }.filterIndexed { i, f -> total += f.length(); !(i >= keep || (i >= 2 && total > budget)) }.map { it.name }.sorted()
            BackupTidy.toDelete(files.shuffled(random), written, BackupService.SAFETY_PREFIX, keep, 0, budget, { it.name }, { it.length() }).forEach { it.delete() }
            assertEquals("round $round", stay, names(dir))
        }
    }
}
