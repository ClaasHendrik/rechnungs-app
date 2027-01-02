package de.chc.rechnung.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import de.chc.rechnung.ui.components.DamagedFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/**
 * A settings file with a checked second copy (773, M 02.01.2027). Every write gets a running number and a checksum and
 * also goes to `….copy` beside the file. When the app first reads its settings, the newer complete one of the two is
 * used: a file that is unreadable, empty or does not match its checksum is kept in files/damaged, never deleted, and
 * the other one is loaded. A stop between the two writes is normal and not damage: the file itself is then the newer
 * one. If neither can be read, the app starts with its defaults and [TO_CONFIRM] is set.
 */
class CheckedPreferences(
    private val context: Context,
    name: String,
    private val restored: String,
    private val lost: String,
) : DataStore<Preferences> {
    private val file = context.preferencesDataStoreFile(name)
    private val second = File(file.path + ".copy")
    private val main = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler {
            DamagedFiles.keep(context, file)
            mutablePreferencesOf(UNREADABLE to true)
        },
        produceFile = { file },
    )
    private val lock = Mutex()
    @Volatile private var checked = false

    override val data: Flow<Preferences> = flow {
        ensureChecked()
        emitAll(main.data.map { visible(it) })
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        ensureChecked()
        return lock.withLock {
            var changed = false
            val written = main.updateData { stored ->
                val before = visible(stored)
                val after = transform(before)
                changed = after != before
                if (changed) sealed(after, (stored[NUMBER] ?: 0L) + 1) else stored
            }
            if (changed) withContext(Dispatchers.IO) { writeSecond(written) }
            visible(written)
        }
    }

    private suspend fun ensureChecked() {
        if (checked) return
        withContext(Dispatchers.IO) { lock.withLock { if (!checked) { check(); checked = true } } }
    }

    private suspend fun check() {
        val existed = file.exists()
        val empty = existed && file.length() == 0L
        val now = main.data.first() // an unreadable file has been replaced by the mark UNREADABLE by now
        val unreadable = now[UNREADABLE] == true
        val copy = read(second)
        if (copy == null && second.exists()) DamagedFiles.keep(context, second)
        val whole = now[SUM] != null && now[SUM] == sum(encode(now))
        when {
            whole && (copy == null || (copy[NUMBER] ?: 0L) <= (now[NUMBER] ?: 0L)) -> if (copy?.get(NUMBER) != now[NUMBER]) writeSecond(now)
            // The file is damaged, missing, or older than its copy.
            copy != null -> {
                if (existed && !unreadable) DamagedFiles.keep(context, file)
                replace(copy, restored)
            }
            // No whole second copy from here on. A file without checksum and without any copy is from an earlier version
            // of the app (or there is none yet): it is taken as it is.
            !unreadable && !empty && now[SUM] == null && now[NUMBER] == null && !second.exists() -> if (existed) runCatching { replace(now, null) }
            else -> {
                if (existed && !unreadable) DamagedFiles.keep(context, file)
                replace(mutablePreferencesOf(TO_CONFIRM to true), lost)
            }
        }
    }

    /** Writes [values] to both files as the newest state. The user is noted down first, so a stop in between is not silent. */
    private suspend fun replace(values: Preferences, tell: String?) {
        if (tell != null) DamagedFiles.tell(context, tell)
        val number = maxOf(values[NUMBER] ?: 0L, main.data.first()[NUMBER] ?: 0L) + 1
        writeSecond(main.updateData { sealed(visible(values), number) })
    }

    private fun visible(values: Preferences): Preferences =
        values.toMutablePreferences().apply { remove(NUMBER); remove(SUM); remove(UNREADABLE) }.toPreferences()

    private fun sealed(values: Preferences, number: Long): Preferences =
        values.toMutablePreferences().apply { this[NUMBER] = number; remove(SUM); this[SUM] = sum(encode(this)) }

    private fun writeSecond(values: Preferences) {
        // No space left: the file itself is written, and the copy catches up with the next write.
        runCatching {
            val body = encode(values)
            val tmp = File(second.path + ".tmp")
            FileOutputStream(tmp).use { out ->
                DataOutputStream(out).apply { writeUTF(sum(body)); write(body); flush() }
                out.fd.sync()
            }
            tmp.renameTo(second)
        }
    }

    /** The second copy: its checksum, then the values. Null if there is none or it is not whole. */
    private fun read(source: File): Preferences? = runCatching {
        if (!source.exists()) return null
        val input = DataInputStream(source.readBytes().inputStream())
        val sum = input.readUTF()
        val body = input.readBytes()
        if (sum(body) != sum) return null
        val data = DataInputStream(body.inputStream())
        fun bytes() = ByteArray(data.readInt()).also { data.readFully(it) }
        fun text() = String(bytes(), Charsets.UTF_8)
        val values = mutablePreferencesOf()
        while (data.available() > 0) {
            val name = text()
            when (data.readByte().toInt().toChar()) {
                'b' -> values[booleanPreferencesKey(name)] = data.readBoolean()
                'i' -> values[intPreferencesKey(name)] = data.readInt()
                'l' -> values[longPreferencesKey(name)] = data.readLong()
                'f' -> values[floatPreferencesKey(name)] = data.readFloat()
                'd' -> values[doublePreferencesKey(name)] = data.readDouble()
                's' -> values[stringPreferencesKey(name)] = text()
                'S' -> values[stringSetPreferencesKey(name)] = List(data.readInt()) { text() }.toSet()
                'B' -> values[byteArrayPreferencesKey(name)] = bytes()
                else -> return null
            }
        }
        values
    }.getOrNull()

    /** Every value but the checksum, in a fixed order. */
    private fun encode(values: Preferences): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun put(b: ByteArray) { out.writeInt(b.size); out.write(b) }
            fun text(s: String) = put(s.toByteArray(Charsets.UTF_8))
            for ((key, value) in values.asMap().entries.sortedBy { it.key.name }) {
                if (key.name == SUM.name) continue
                text(key.name)
                when (value) {
                    is Boolean -> { out.writeByte('b'.code); out.writeBoolean(value) }
                    is Int -> { out.writeByte('i'.code); out.writeInt(value) }
                    is Long -> { out.writeByte('l'.code); out.writeLong(value) }
                    is Float -> { out.writeByte('f'.code); out.writeFloat(value) }
                    is Double -> { out.writeByte('d'.code); out.writeDouble(value) }
                    is String -> { out.writeByte('s'.code); text(value) }
                    is Set<*> -> { out.writeByte('S'.code); out.writeInt(value.size); value.map { it.toString() }.sorted().forEach(::text) }
                    is ByteArray -> { out.writeByte('B'.code); put(value) }
                }
            }
        }
        return bytes.toByteArray()
    }

    private fun sum(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        /** Set when the settings were lost: Kontor numbers no document until „Firmendaten & Steuer“ was saved once. */
        val TO_CONFIRM = booleanPreferencesKey("check_to_confirm")
        private val NUMBER = longPreferencesKey("check_number")
        private val SUM = stringPreferencesKey("check_sum")
        private val UNREADABLE = booleanPreferencesKey("check_unreadable")
    }
}

/** Use in place of `preferencesDataStore(name)`: one instance per process, as there. */
fun checkedPreferences(name: String, restored: String, lost: String) = object : ReadOnlyProperty<Context, DataStore<Preferences>> {
    private var instance: DataStore<Preferences>? = null
    override fun getValue(thisRef: Context, property: KProperty<*>): DataStore<Preferences> = synchronized(this) {
        instance ?: CheckedPreferences(thisRef.applicationContext, name, restored, lost).also { instance = it }
    }
}
