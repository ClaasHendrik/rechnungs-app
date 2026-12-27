package de.chc.rechnung.domain.backup

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import de.chc.rechnung.domain.ExportLog
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.io.OutputStream
import java.math.BigInteger
import java.security.DigestOutputStream
import java.security.MessageDigest

/**
 * 772: has anything changed since the last backup? Compared are the rows of all tables, not the bytes of the database file:
 * those change with every start of the app and with every refresh from the extra apps, without any change in the data.
 *
 * Left out is only what is named here: `android_metadata` (language of the phone) and the log's lines about backups, which
 * every backup writes itself. Everything else counts, also a table, setting or folder added later. The backup itself is
 * complete in any case.
 */
internal object BackupCompare {
    private const val LANGUAGE = "android_metadata"
    private const val LOG = ExportLog.DIR + "/" + ExportLog.FILE

    /** Same data, same value. Null: could not be compared, so a new backup is due. */
    fun valueOf(contents: BackupContents, work: File): String? = try {
        hash { out ->
            tables(contents.database, work, out)
            val settings = JSONObject(contents.settingsJson)
            settings.keys().asSequence().toList().sorted().forEach { out.text(it); out.text(settings.get(it).toString()) }
            for ((path, data) in contents.files.toSortedMap()) {
                if (data is FileBlob && !data.file.exists()) continue
                val content = (if (path == LOG) logWithoutBackups(data) else hash { o -> data.open().use { it.copyTo(o) } }) ?: continue
                out.text(path); out.write(content)
            }
        }.joinToString("") { "%02x".format(it) }
    } catch (e: Exception) { null }

    private fun hash(write: (DataOutputStream) -> Unit): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        DataOutputStream(DigestOutputStream(NOWHERE, md)).use(write)
        return md.digest()
    }
    private object NOWHERE : OutputStream() {
        override fun write(b: Int) {}
        override fun write(b: ByteArray, off: Int, len: Int) {}
    }
    private fun DataOutputStream.bytes(b: ByteArray) { writeInt(b.size); write(b) }
    private fun DataOutputStream.text(s: String) = bytes(s.toByteArray())

    /** Read in a copy: opening a database can change its file, and [database] is what goes into the backup. */
    private fun tables(database: BackupBlob, work: File, out: DataOutputStream) {
        val copy = File(work, "compare")
        try {
            copy.outputStream().use { o -> database.open().use { it.copyTo(o) } }
            SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                out.writeInt(db.version)
                val names = db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name <> '$LANGUAGE' ORDER BY name", null).use { c -> List(c.count) { c.moveToPosition(it); c.getString(0) } }
                for (name in names) db.rawQuery("SELECT * FROM \"$name\"", null).use { c ->
                    out.text(name); c.columnNames.forEach { out.text(it) }
                    // The order of the rows does not matter. A sum, so that two equal rows do not cancel each other out.
                    var sum = BigInteger.ZERO; var rows = 0
                    while (c.moveToNext()) { sum += BigInteger(1, hash { row(c, it) }); rows++ }
                    out.writeInt(rows); out.bytes(sum.toByteArray())
                }
            }
        } finally { SQLiteDatabase.deleteDatabase(copy) }
    }

    private fun row(c: Cursor, out: DataOutputStream) {
        for (i in 0 until c.columnCount) {
            val type = c.getType(i); out.writeByte(type)
            when (type) {
                Cursor.FIELD_TYPE_INTEGER -> out.writeLong(c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> out.writeDouble(c.getDouble(i))
                Cursor.FIELD_TYPE_BLOB -> out.bytes(c.getBlob(i))
                Cursor.FIELD_TYPE_STRING -> out.text(c.getString(i))
            }
        }
    }

    /** Null if there is nothing in the log but backups: the first one creates the file. */
    private fun logWithoutBackups(log: BackupBlob): ByteArray? {
        var lines = 0
        val value = hash { out ->
            log.open().bufferedReader().useLines { all ->
                all.filter { it.isNotBlank() && ExportLog.parse(it)?.action !in BackupService.LOG_ACTIONS }.forEach { out.text(it); lines++ }
            }
        }
        return value.takeIf { lines > 0 }
    }
}

/** What the last backup left behind, so that „nothing has changed“ is only said while it is still there. */
data class LastBackup(val hash: String?, val fileName: String, val size: Long, val targetFile: Uri?, val at: Long)
