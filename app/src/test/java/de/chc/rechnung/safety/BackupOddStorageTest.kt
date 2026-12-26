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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.time.LocalDateTime

/** A storage that can behave in every odd way a cloud app might. */
class OddStorage : ContentProvider() {
    class E(var id: String, var name: String, val f: File)
    override fun onCreate() = true
    private fun e(u: Uri) = all.firstOrNull { it.id == DocumentsContract.getDocumentId(u) }
    override fun query(uri: Uri, projection: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val c = MatrixCursor(projection!!)
        fun row(x: E?) { val r = c.newRow(); r.add(Document.COLUMN_DOCUMENT_ID, x?.id ?: "root").add(Document.COLUMN_DISPLAY_NAME, x?.name ?: "root")
            r.add(Document.COLUMN_MIME_TYPE, if (x == null) Document.MIME_TYPE_DIR else "application/zip").add(Document.COLUMN_FLAGS, if (x == null) Document.FLAG_DIR_SUPPORTS_CREATE else Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE)
            if (x != null) { if (Document.COLUMN_SIZE in projection) asked++; r.add(Document.COLUMN_SIZE, size(x)) } }
        if (uri.lastPathSegment == "children") all.filter(listed).forEach { row(it); if (twice(it)) row(it) }
        else if (DocumentsContract.getDocumentId(uri) == "root") row(null) else e(uri)?.let { row(it) }
        return c
    }
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        @Suppress("DEPRECATION") val uri = extras!!.getParcelable<Uri>("uri")!!
        if (method == "android:deleteDocument") { if (deleteFails) throw IllegalStateException("TEST"); all.remove(e(uri)); return Bundle() }
        val n = E("new" + ++count, rename(extras.getString(Document.COLUMN_DISPLAY_NAME)!!), File(dir, "f$count").apply { createNewFile() }); all += n
        return Bundle().apply { putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(uri, n.id)) }
    }
    override fun openFile(uri: Uri, m: String): ParcelFileDescriptor {
        val x = e(uri)!!; onOpen()
        return ParcelFileDescriptor.open(x.f, ParcelFileDescriptor.parseMode(m)).also { if (moves) x.id = "moved" + x.id }
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
    companion object {
        val all = mutableListOf<E>(); var count = 0; var asked = 0; lateinit var dir: File
        var size: (E) -> Long? = { it.f.length() }; var listed: (E) -> Boolean = { true }; var twice: (E) -> Boolean = { false }
        var rename: (String) -> String = { it }; var onOpen: () -> Unit = {}; var moves = false; var deleteFails = false
        fun reset() { all.clear(); count = 0; asked = 0; size = { it.f.length() }; listed = { true }; twice = { false }; rename = { it }; onOpen = {}; moves = false; deleteFails = false }
    }
}

/** What the tests with [OddStorage] have in common. */
abstract class WithOddStorage {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val config get() = BackupConfig(app)
    protected val local get() = BackupService.localDir(app)

    @Before fun place() {
        AppDatabase.closeAndReset(); OddStorage.reset(); OddStorage.dir = File(app.cacheDir, "odd").apply { deleteRecursively(); mkdirs() }
        Robolectric.buildContentProvider(OddStorage::class.java).create("test.odd")
        config.password = null; config.clearTarget(); local.listFiles()!!.forEach { it.delete() }; folder(); customer("TEST 1")
    }
    protected fun folder() = config.setTarget(BackupConfig.TargetKind.FOLDER, DocumentsContract.buildTreeDocumentUri("test.odd", "root"), "TEST Ordner")
    protected fun file() {
        OddStorage.all += OddStorage.E("one", "Kontor.zip", File(OddStorage.dir, "one").apply { createNewFile() })
        config.setTarget(BackupConfig.TargetKind.FILE, DocumentsContract.buildDocumentUri("test.odd", "one"), "TEST Datei")
    }
    protected fun customer(n: String) = runBlocking { app.database.customerDao().upsert(Customer(name = n)) }
    protected fun put(id: String, name: String) { OddStorage.all += OddStorage.E(id, name, File(OddStorage.dir, "x$id").apply { writeText("TEST") }) }
    protected fun auto(at: Long = System.currentTimeMillis()) = runBlocking { BackupService.run(app, force = false, manual = false, now = at) }
    protected fun hand() = runBlocking { BackupService.run(app, force = true) }
    protected fun whole(f: File) = runCatching { BackupArchive.openFile(f, null).use { BackupArchive.ENTRY_DATABASE in BackupArchive.hashes(it) } }.getOrDefault(false)
}

/** 772: which copies stay in a folder of a storage that does odd things. Cases found in the second check. */
@RunWith(AndroidJUnit4::class)
class BackupOddStorageTest : WithOddStorage() {
    private fun evenings(r: IntRange, tag: String = "old", shift: Long = 0) = r.forEach { put("$tag$it", BackupService.fileName(false, LocalDateTime.now().minusDays(it.toLong()).plusHours(shift), manual = false)) }
    /** Twelve evenings and two files of the user. */
    private fun ready() { evenings(1..12); put("foreignA", "Urlaub.zip"); put("foreignB", BackupService.FILE_PREFIX + "2020-01-01_2100 wichtig.zip") }
    private fun there() = OddStorage.all.map { it.id }
    private fun older() = there().filter { "new" !in it && "foreign" !in it }
    private fun newOnes() = OddStorage.all.filter { "new" in it.id }
    private fun old(r: IntRange) = r.map { "old$it" }
    private fun done(r: BackupService.RunResult = hand()) { assertTrue("$r", r is BackupService.RunResult.Done); assertTrue("the new one: ${there()}", newOnes().any { whole(it.f) }) }
    private fun check(stay: List<String>, foreign: Int = 2) { assertEquals(stay, older()); assertEquals("files of the user", foreign, there().count { "foreign" in it }) }

    @Test fun plain() { ready(); done(); check(old(1..9)) }
    @Test fun everySizeIsZero() {
        ready(); OddStorage.size = { 0L }; done(); check(old(1..9))
        customer("TEST 2"); done(auto()); check(old(1..8)); assertEquals(2, newOnes().size)
    }
    @Test fun recentSizesLate() { ready(); OddStorage.size = { if (it.id in old(1..3) || "new" in it.id) 0L else it.f.length() }; done(); check(old(1..12)) }
    @Test fun newOneNotListedYet() { ready(); OddStorage.listed = { "new" !in it.id }; done(); check(old(1..12)) }
    @Test fun newOneListedTwice() { ready(); OddStorage.twice = { "new" in it.id }; done(); check(old(1..9)) }
    @Test fun listedTwiceAndTheOthersLater() {
        (1..12).forEach { put("later$it", BackupService.fileName(false, LocalDateTime.now().plusHours(it.toLong()), true)) }
        OddStorage.twice = { "new" in it.id }; done(); check((4..12).map { "later$it" }, foreign = 0)
    }
    @Test fun allListedTwice() { ready(); OddStorage.twice = { true }; done(); check(old(1..9)) }
    @Test fun deletingFails() { ready(); OddStorage.deleteFails = true; done(); check(old(1..12)) }
    @Test fun storageRenames() { ready(); OddStorage.rename = { "Kopie von $it" }; done(); check(old(1..9)) }
    /** Then the new one cannot be found again, and nothing goes. */
    @Test fun storageRenamesAndMoves() {
        ready(); OddStorage.rename = { it.replace(".zip", " (1).zip") }; OddStorage.moves = true
        repeat(3) { customer("TEST n$it"); done(auto()) }; check(old(1..12)); assertEquals(3, newOnes().size)
    }
    @Test fun onlyAPartArrived() { ready(); OddStorage.size = { if ("new" in it.id) 100L else it.f.length() }; done(); check(old(1..12)) }
    @Test fun twoClocks() {
        for (hours in listOf(-49L, -5L, 5L, 49L)) {
            OddStorage.reset(); evenings(1..5); evenings(0..5, "other", hours); done()
            assertTrue("$hours h: ${there()}", "old1" in there() && older().size >= 9)
        }
    }
    @Test fun quietPhoneBesideABusyOne() {
        put("quiet", BackupService.fileName(false, LocalDateTime.now().minusDays(20), manual = false)); evenings(1..10); done(); check(old(1..9), foreign = 0)
    }
    /** Two different files with the name of the new one, as some clouds allow: both stay. */
    @Test fun sameNameAsTheNewOne() {
        ready(); OddStorage.rename = { n -> n.also { if ("twin" !in there()) put("twin", it) } }
        (1..12).forEach { put("later$it", BackupService.fileName(false, LocalDateTime.now().plusHours(it.toLong()), true)) }
        done(); assertTrue("${there()}", "twin" in there())
    }
    /** After the update, or with many old ones: three each evening, the oldest first. */
    @Test fun threeAtMostInOneRun() {
        evenings(1..20); done(); check(old(1..17), foreign = 0)
        customer("TEST 2"); done(auto()); check(old(1..14), foreign = 0); customer("TEST 3"); done(auto()); check(old(1..11), foreign = 0)
        customer("TEST 4"); done(auto()); check(old(1..8), foreign = 0)
        customer("TEST 5"); done(auto()); check(old(1..5), foreign = 0)
    }
    /** A folder like „Downloads“: the storage is asked about our copies only. */
    @Test fun sizeAskedForOursOnly() {
        ready(); repeat(200) { put("foreign$it", "Bild $it.jpg") }; OddStorage.asked = 0; done()
        check(old(1..9), foreign = 202); assertEquals("asked for the size: twelve evenings and the new one", 13, OddStorage.asked)
    }
}
