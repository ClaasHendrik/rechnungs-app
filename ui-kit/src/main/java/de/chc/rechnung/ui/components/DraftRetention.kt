package de.chc.rechnung.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import de.chc.verbund.KontorMark
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.io.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Unsaved input survives leaving an editor (build 721, Claas decision D-1, 07.12.2026) and, since 744, also closing the
 * editor with the back arrow and Android ending the app (interface rule 3, Claas 17.12.2026).
 *
 * In memory: [DraftScope] puts a [DraftStore] ViewModel around a full-screen editor route; [retain] replaces `remember`
 * for the editor's top-level form state and returns the same state object when the editor is shown again.
 *
 * On disk (744, one per record since 772): a scope opened with `persistAs` writes the editor's named state ([retain] with
 * `id`) to one file per record ([Unfinished]); every new record has its own. It is written only once something differs
 * from what the editor loaded ([DraftBaseline]), every 2 s while open, when the app goes to the background and when
 * the editor closes. Saving/finishing/deleting calls [rememberDraftDiscard] and the file goes away. When the same form
 * (same type, same record; 0 = a new one) is opened again, [UnfinishedPrompt] offers „Weiter bearbeiten“ or
 * „Neu beginnen“ / „Änderungen verwerfen“ (loud red, rule 7). Not part of the backup: it is a scratch pad.
 *
 * Outside a [DraftScope] (e.g. an editor inside the tablet two-pane layout without a scope) [retain] is a plain `remember`.
 */
class DraftStore : ViewModel() {
    val values = HashMap<String, Any?>()
    /** store key -> stable id, for values that may be written to disk. */
    val named = HashMap<String, String>()
    /** Values read from a slot the user chose to continue; consumed by [retain] on first use. */
    internal var restored: Map<String, Any?> = emptyMap()
    internal var decided = false
    internal var fromSlot = false
    internal var baseline: ByteArray? = null
    internal var lastWritten: ByteArray? = null
    /** Saved (or deleted) since the editor was opened: start clean next time (two-pane stores live longer). */
    internal var savedSinceOpen = false
    internal var type: String? = null
    internal var recordId: Long = 0L
    /** The file this editor writes to; null until something was written or continued. */
    internal var file: String? = null
    /** Which pages of the extra app this input belongs to ([KontorMark.restarts]), -1 until the editor is shown. */
    internal var restart = -1
    /**
     * The kept input was made before a restore of Kontor and was continued without its record numbers. A form of a stored
     * record takes them from the record and then says [linksTaken].
     */
    var linksDropped = false
        private set
    internal fun dropLinks() { linksDropped = true }
    fun linksTaken() { linksDropped = false }

    /**
     * Snapshot of all named values as bytes (stable order). Every value is written on its own, so one that can't be stored
     * leaves only a mark ([Unfinished.NOT_KEPT]) and never costs the others of a new record. For a stored one see [Unfinished.offered].
     */
    fun snapshot(): ByteArray? {
        val map = java.util.TreeMap<String, ByteArray>()
        for ((key, id) in named) {
            if (Unfinished.isTransient(id)) continue
            val v = values[key]
            map[key] = Unfinished.pack(v)?.let { Unfinished.bytes(it) } ?: if (Unfinished.isFormState(v)) Unfinished.NOT_KEPT else continue
        }
        // The extra apps note which state of Kontor's data the record numbers in this input belong to.
        if (restart >= 0) KontorMark.of(restart)?.let { m -> Unfinished.bytes(m)?.let { map[Unfinished.MARK] = it } }
        return Unfinished.bytes(map)
    }

    /** Writes the slot if the input differs from what was loaded; clears it again if the user undid every change. */
    fun persistIfChanged(context: Context) {
        val t = type ?: return
        if (baseline == null && !fromSlot) return // editor not loaded yet
        val now = snapshot() ?: return
        if (!fromSlot && Unfinished.sameInput(now, baseline)) { clearOwn(context); return }
        if (Unfinished.sameInput(now, lastWritten) && Unfinished.markOf(now) == lastWritten?.let { Unfinished.markOf(it) }) return
        // What another visit has kept for this record is never overwritten: it was not offered here, e.g. as Kontor did not answer.
        Unfinished.setAsideOther(context, t, recordId, file, lastWritten, now)
        // No space left: the input is still on the screen, the next round tries again.
        file = runCatching { Unfinished.write(context, Unfinished.Slot(t, recordId, System.currentTimeMillis(), now, file)) }.getOrNull() ?: return
        lastWritten = now
    }

    /** Removes the file if it still holds what this editor wrote; anything else is not this editor's to remove. */
    private fun clearOwn(context: Context) {
        val name = file; val mine = lastWritten
        if (name != null && mine != null) Unfinished.clearFile(context, name, mine)
        file = null; lastWritten = null
    }

    /** Ids of form state that can't be written to disk (should be empty; checked by tests). */
    fun unstorable(): List<String> = named.filter { (key, id) ->
        !Unfinished.isTransient(id) && Unfinished.isFormState(values[key]) && Unfinished.pack(values[key])?.let { Unfinished.bytes(it) } == null
    }.values.sorted()

    /** After saving/deleting: the slot goes, what is on screen now is the new "unchanged" state. */
    fun discard(context: Context) {
        clearOwn(context)
        fromSlot = false
        baseline = snapshot()
        savedSinceOpen = true
    }

    fun resetMemory() {
        values.clear(); named.clear(); restored = emptyMap()
        decided = false; fromSlot = false; baseline = null; lastWritten = null; file = null; savedSinceOpen = false
        restart = -1; linksDropped = false
    }
}

val LocalDraftStore = staticCompositionLocalOf<DraftStore?> { null }

/**
 * For apps with their own back stack instead of a navigation graph: there the stores live as long as the activity, so
 * the input of a page that left the stack is forgotten here. The file slot stays – opening the form again asks as usual.
 * [open] = the store keys of the pages now on the stack.
 */
@Composable
fun ForgetClosedDrafts(open: List<String>) {
    var seen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(listOf<String>()) }
    val closed = seen.filter { it !in open }
    closed.forEach { key ->
        androidx.compose.runtime.key(key) {
            val store: DraftStore = viewModel(key = key)
            LaunchedEffect(Unit) { store.resetMemory(); seen = seen - key }
        }
    }
    LaunchedEffect(open) { seen = (seen + open).distinct() }
}

/**
 * @param persistAs form type for the on-disk slot (see [Unfinished.TYPES]); null = memory only (as before 744).
 * @param recordId the record being edited, 0 = a new one.
 * @param stillEditable checked before offering saved changes of an existing record (e.g. the invoice is still
 *   without a number); if false they are not offered, so changes never land on a finished document. They stay on the disk:
 *   „false“ can also mean that Kontor did not answer.
 * @param sameRecord for the apps whose records are in Kontor: is the stored record still the one the form had loaded (its value
 *   „existing“)? After a restore of Kontor the number can belong to another record. If not, or if Kontor does not say, the
 *   input is not offered and stays on the disk.
 */
@Composable
fun DraftScope(
    persistAs: String? = null,
    recordId: Long = 0L,
    onBack: () -> Unit = {},
    /** Own store per opened entry where several editors share one navigation entry (tablet two-pane). */
    storeKey: String? = null,
    stillEditable: suspend (Long) -> Boolean = { true },
    sameRecord: (suspend (Long, Any?) -> Boolean)? = null,
    content: @Composable () -> Unit
) {
    val store: DraftStore = viewModel(key = storeKey)
    val context = LocalContext.current.applicationContext
    if (persistAs != null) {
        if (store.restart < 0) store.restart = KontorMark.restarts.value
        var decided by remember { mutableStateOf(store.decided) }
        var slots by remember { mutableStateOf(emptyList<Unfinished.Slot>()) }
        var at by remember { mutableStateOf(0) }
        if (!decided) {
            LaunchedEffect(Unit) {
                val kept = Unfinished.offered(context, persistAs, recordId)
                    .filter { recordId == 0L || sameRecord == null || sameRecord(recordId, Unfinished.loadedRecord(it)) }
                if (kept.isNotEmpty() && (recordId == 0L || stillEditable(recordId))) slots = kept
                else { store.decided = true; decided = true }
            }
            val s = slots.getOrNull(at) ?: return
            UnfinishedPrompt(
                slot = s,
                onBack = onBack,
                onContinue = {
                    var kept = Unfinished.unpackAll(s.payload).orEmpty(); store.fromSlot = true
                    val made = Unfinished.markOf(s.payload)
                    val now = KontorMark.current()
                    // Kontor has not answered yet: judged when it does.
                    if (made != null && now == null) KontorMark.resume(made)
                    if (made != null && now != null && made != now) { kept = kept.filterKeys { !Unfinished.isLink(s.type, it) }; store.dropLinks() }
                    store.restored = kept
                    store.file = Unfinished.resume(context, s); store.lastWritten = s.payload
                    store.decided = true; decided = true
                },
                onDiscard = { Unfinished.remove(context, s); store.decided = true; decided = true },
                more = slots.size - 1,
                onNext = { at = (at + 1) % slots.size }
            )
            return
        }
        store.type = persistAs
        store.recordId = recordId
        LaunchedEffect(store) { while (true) { delay(2000); store.persistIfChanged(context) } }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(lifecycle, store) {
            val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) store.persistIfChanged(context) }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                store.persistIfChanged(context)
                // A new record that was saved must not come back as "new" (its id is in the state) – start clean.
                if (store.savedSinceOpen && store.recordId == 0L) store.resetMemory()
            }
        }
    }
    CompositionLocalProvider(LocalDraftStore provides store) { content() }
}

/**
 * Tells the scope that the editor has finished loading: what is on screen now counts as "nothing changed yet".
 * Call once with the editor's loaded flag (or `true` for editors that load nothing).
 */
@Composable
fun DraftBaseline(ready: Boolean) {
    val store = LocalDraftStore.current ?: return
    LaunchedEffect(ready) { if (ready && store.baseline == null && !store.fromSlot) store.baseline = store.snapshot() }
}

/** Returns a function to call after saving, finishing or deleting: the unfinished input is no longer needed. */
@Composable
fun rememberDraftDiscard(): () -> Unit {
    val store = LocalDraftStore.current
    val context = LocalContext.current.applicationContext
    return remember(store) { { store?.discard(context) } }
}

/**
 * Like `remember(keys) { init() }`, but inside a [DraftScope] the value outlives the composition. With [id] (744) the
 * value is also written to disk for scopes with `persistAs`; ids are "File.function.variable" and must stay unique.
 * Use it only for top-level editor state, not inside loops.
 */
@Composable
fun <T> retain(vararg keys: Any?, id: String? = null, init: () -> T): T {
    val store = LocalDraftStore.current
    val position = currentCompositeKeyHash
    return remember(*keys) {
        if (store == null) init()
        else {
            val key = (id ?: position.toString()) + ":" + keys.contentHashCode()
            if (id != null) store.named[key] = id
            @Suppress("UNCHECKED_CAST")
            when {
                store.values.containsKey(key) -> store.values[key] as T
                id != null && store.restored.containsKey(key) && !Unfinished.isTransient(id) ->
                    (runCatching { Unfinished.rewrap(init(), store.restored[key]) as T }.getOrElse { init() }).also { store.values[key] = it }
                else -> init().also { store.values[key] = it }
            }
        }
    }
}

/**
 * The on-disk slots in `files/unfinished/`: `<type>.<record>.bin` for a stored record, `<type>.new-<time>.bin` for each new one,
 * `<type>.<record>.<time>.refused` for input that was set aside. What a file holds is said by its content, not by its name.
 * Up to 771 there was one `<type>.bin` per form type; such a file (also from a backup) only gets its new name, see [takeOver].
 */
object Unfinished {
    /** Form types with a slot and their German noun for the prompt. */
    val TYPES = mapOf(
        "invoice" to "Rechnung", "offer" to "Angebot", "order" to "Auftrag",
        "customer" to "Kunde", "product" to "Artikel", "expense" to "Beleg",
        // Module „Zeiten & Projekte“ (module session).
        "project" to "Projekt", "timeentry" to "Zeiteintrag"
    )

    /** @param file its name on the disk, null if it has none yet. */
    class Slot(val type: String, val recordId: Long, val savedAt: Long, val payload: ByteArray, internal val file: String? = null)

    private const val MAGIC = 0x4B4F4E55 // "KONU"

    private fun dir(context: Context) = File(context.filesDir, "unfinished").apply { mkdirs() }

    /** A name no file has yet: [name] of [at] or of the first free moment after it. */
    private fun free(dir: File, at: Long, name: (Long) -> String): String = generateSequence(at) { it + 1 }.map(name).first { !File(dir, it).exists() }
    private fun newName(dir: File, type: String, at: Long) = free(dir, at) { "$type.new-$it.bin" }
    private fun recordName(type: String, recordId: Long) = "$type.$recordId.bin"

    /** Writes [slot] and returns the name of its file: its own, that of the record, or a new one for a new record. */
    fun write(context: Context, slot: Slot): String {
        val dir = dir(context)
        val name = slot.file ?: if (slot.recordId != 0L) recordName(slot.type, slot.recordId) else newName(dir, slot.type, slot.savedAt)
        write(File(dir, name), slot)
        return name
    }

    private fun write(target: File, slot: Slot) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        DataOutputStream(tmp.outputStream()).use { out ->
            out.writeInt(MAGIC); out.writeUTF(slot.type); out.writeLong(slot.recordId); out.writeLong(slot.savedAt)
            out.writeInt(slot.payload.size); out.write(slot.payload)
        }
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }

    /** Everything kept for [type], the newest first; with [recordId] only that record's (0 = all new ones). */
    fun list(context: Context, type: String, recordId: Long? = null): List<Slot> {
        val dir = dir(context)
        takeOver(dir, type)
        return dir.listFiles().orEmpty().filter { it.name.startsWith("$type.") && !it.name.endsWith(".tmp") }.mapNotNull { read(it) }
            .filter { it.type == type && (recordId == null || it.recordId == recordId) }.sortedByDescending { it.savedAt }
    }

    /** The newest one of [type], whatever record it belongs to. */
    fun read(context: Context, type: String): Slot? = list(context, type).firstOrNull()

    /** What can be offered when the form is opened. What can't be read, or not safely ([usable]), is not shown, but stays on the disk. */
    fun offered(context: Context, type: String, recordId: Long): List<Slot> = list(context, type, recordId)
        .filter { s -> if (nothingEntered(s)) { remove(context, s); false } else usable(s) }

    /** The record as the form had loaded it (its value „existing“), null if it holds none. */
    internal fun loadedRecord(slot: Slot): Any? = unpackAll(slot.payload)?.entries
        ?.firstOrNull { it.key.substringBeforeLast(':').endsWith(".existing") }?.let { (it.value as? Array<*>)?.getOrNull(1) }

    /** `<type>.bin` of 771 gets the name of its record. If that record has newer input already, both stay. */
    private fun takeOver(dir: File, type: String) {
        val old = File(dir, "$type.bin")
        val s = read(old) ?: return
        val name = if (s.recordId == 0L) newName(dir, type, s.savedAt) else recordName(type, s.recordId)
        old.renameTo(File(dir, if (File(dir, name).exists()) refusedName(dir, s) else name))
    }

    private fun read(f: File): Slot? = runCatching {
        if (!f.exists()) return null
        DataInputStream(f.inputStream()).use { inp ->
            if (inp.readInt() != MAGIC) return null
            val t = inp.readUTF(); val rec = inp.readLong(); val at = inp.readLong()
            val bytes = ByteArray(inp.readInt()); inp.readFully(bytes)
            Slot(t, rec, at, bytes, f.name)
        }
    }.getOrNull()

    fun remove(context: Context, slot: Slot) { slot.file?.let { File(dir(context), it).delete() } }

    /** Removes the file if it holds exactly [payload]. */
    internal fun clearFile(context: Context, name: String, payload: ByteArray) {
        val f = File(dir(context), name)
        if (read(f)?.payload?.contentEquals(payload) == true) f.delete()
    }

    /** Removes what holds exactly this input of this record, because it has just been saved. */
    fun clearSaved(context: Context, type: String, recordId: Long, payload: ByteArray) =
        list(context, type, recordId).filter { sameInput(it.payload, payload) }.forEach { remove(context, it) }

    // Input that was set aside: it could not be saved after its page was left, or newer input for the same record needs the place.
    // It has files of its own, so nothing overwrites it, and it is offered like the rest.
    private fun refusedName(dir: File, s: Slot) = free(dir, s.savedAt) { "${s.type}.${s.recordId}.$it.refused" }
    fun keepRefused(context: Context, slot: Slot) { val dir = dir(context); write(File(dir, refusedName(dir, slot)), slot) }

    /** Before [name] (null = the record's file) is written: input in it that is neither [mine] nor the same as [now] is set aside. */
    internal fun setAsideOther(context: Context, type: String, recordId: Long, name: String?, mine: ByteArray?, now: ByteArray?) {
        val dir = dir(context)
        val f = File(dir, name ?: if (recordId != 0L) recordName(type, recordId) else return)
        val there = read(f) ?: return
        if (mine != null && there.payload.contentEquals(mine) || now != null && sameInput(there.payload, now)) return
        f.renameTo(File(dir, refusedName(dir, there)))
    }

    /** The user goes on with [slot]: its file becomes the one the editor writes to. Returns its name. */
    internal fun resume(context: Context, slot: Slot): String {
        val name = slot.file ?: return write(context, slot)
        if (!name.endsWith(".refused")) return name
        val dir = dir(context)
        setAsideOther(context, slot.type, slot.recordId, null, null, null)
        val target = if (slot.recordId != 0L) recordName(slot.type, slot.recordId) else newName(dir, slot.type, slot.savedAt)
        return if (File(dir, name).renameTo(File(dir, target))) target else name
    }

    fun clearAll(context: Context) { dir(context).listFiles()?.forEach { it.delete() } }

    /** Dialog flags and similar are never brought back (a restored editor must not pop up a dialog). */
    fun isTransient(id: String): Boolean = id.substringAfterLast('.').let { n -> TRANSIENT_PREFIXES.any { n.startsWith(it) } }

    /**
     * Retained values that are never written to a slot: open dialogs, progress flags, messages, and pictures/files
     * picked from the camera or the file manager (a bitmap is too big, and a picked file's permission does not
     * survive a restart – the user picks it again). „known…“: lists that were only loaded. They load again after a turn,
     * also while a stored form is closing, and must not count as new input then. „suggestion…“: what was read from a picked
     * file; the file is not kept either, and what the user took over is in the fields.
     */
    private val TRANSIENT_PREFIXES = listOf("show", "pending", "confirm", "saving", "message", "preview", "attachment", "reasonFor", "known", "suggestion")

    /** Form state (a value the user edits); other retained objects (focus handles …) are skipped when not storable. */
    fun isFormState(v: Any?) = v is MutableState<*> || v is SnapshotStateList<*> || v is SnapshotStateMap<*, *>

    /** [kind, value] for a retained object, or null if it can't be stored. */
    fun pack(v: Any?): Array<Any?>? = when (v) {
        null -> arrayOf("N", null)
        is SnapshotStateList<*> -> if (v.all { it == null || it is Serializable }) arrayOf("L", ArrayList(v)) else null
        is SnapshotStateMap<*, *> -> if (v.all { (k, x) -> (k == null || k is Serializable) && (x == null || x is Serializable) }) arrayOf("M", HashMap(v)) else null
        is MutableState<*> -> v.value.let { x -> if (x == null || x is Serializable) arrayOf("S", x) else null }
        is BooleanArray -> arrayOf("A", v.copyOf())
        is Serializable -> arrayOf("V", v)
        else -> null
    }

    /** Puts a stored value into the freshly created holder [fresh] (same type as when it was stored). */
    @Suppress("UNCHECKED_CAST")
    fun rewrap(fresh: Any?, stored: Any?): Any? {
        val packed = stored as Array<Any?>
        val value = packed[1]
        return when (packed[0]) {
            "S" -> (fresh as MutableState<Any?>).also { it.value = value }
            "L" -> (fresh as SnapshotStateList<Any?>).also { it.clear(); it.addAll(value as List<Any?>) }
            "M" -> (fresh as SnapshotStateMap<Any?, Any?>).also { it.clear(); it.putAll(value as Map<Any?, Any?>) }
            "A" -> (value as BooleanArray).copyOf()
            "N" -> null
            else -> value
        }
    }

    /** The key of the restore mark in a payload ([KontorMark]); not a value of the form. */
    internal const val MARK = "\u0000mark"

    /** The restore mark kept with the input, null if none was (Kontor's own forms, and input kept before 773). */
    @Suppress("UNCHECKED_CAST")
    fun markOf(payload: ByteArray): String? = runCatching {
        ((readObject(payload) as Map<String, Any?>)[MARK] as? ByteArray)?.let { readObject(it) as? String }
    }.getOrNull()

    /** The values that hold the number of a record in Kontor, per form. */
    private val LINKS = mapOf(
        "project" to setOf("customerId", "offerId", "orderId"),
        "timeentry" to setOf("project", "projectCreated", "productId"),
    )

    fun isLink(type: String, key: String): Boolean = nameOf(key) in LINKS[type].orEmpty()

    /** True if continuing [slot] now leaves out record numbers that were chosen in it. */
    fun losesLinks(slot: Slot): Boolean {
        val made = markOf(slot.payload) ?: return false
        val now = KontorMark.current() ?: return false
        return made != now && unpackAll(slot.payload).orEmpty().any { (k, v) -> isLink(slot.type, k) && (v as? Array<*>)?.getOrNull(1) != null }
    }

    /** Stands for a value that could not be written. */
    internal val NOT_KEPT = ByteArray(0)

    internal fun bytes(v: Any): ByteArray? = runCatching {
        ByteArrayOutputStream().also { bos -> ObjectOutputStream(bos).use { it.writeObject(v) } }.toByteArray()
    }.getOrNull()

    private fun readObject(bytes: ByteArray): Any? = SafeObjectInput(ByteArrayInputStream(bytes)).use { it.readObject() }

    /** What a payload holds, and the names of those values that could not be written or read. */
    private class Values(val all: Map<String, Any?>, val missing: Set<String>) {
        fun value(name: String) = all.entries.firstOrNull { nameOf(it.key) == name }?.let { (it.value as? Array<*>)?.getOrNull(1) }
    }
    private fun nameOf(key: String) = key.substringBeforeLast(':').substringAfterLast('.')

    /** Null if nothing can be read. Up to 771 the values were written together; there one unreadable value still costs all. */
    @Suppress("UNCHECKED_CAST")
    private fun values(payload: ByteArray): Values? = runCatching {
        val out = HashMap<String, Any?>(); val missing = HashSet<String>()
        for ((key, v) in readObject(payload) as Map<String, Any?>) {
            if (key == MARK) continue
            if (v !is ByteArray) out[key] = v
            else runCatching { readObject(v) }.onSuccess { out[key] = it }.onFailure { missing += nameOf(key) }
        }
        Values(out, missing)
    }.getOrNull()

    /** The values of a payload that can be read; null if none can (e.g. written by an older app version with other classes). */
    fun unpackAll(payload: ByteArray): Map<String, Any?>? = values(payload)?.all

    /** Names of the values missing in [slot], because they could not be written or read; null if nothing can be read. */
    fun missing(slot: Slot): Set<String>? = values(slot.payload)?.missing

    /**
     * Can the user go on with [slot]? With every value there, yes. One is missing after an update that changed its class: changes to
     * a stored record are then never used, or the form would store it a second time (its loaded record is gone) or without its
     * positions. That also counts for a record stored from a form that was opened for a new one. New input is worth offering
     * without a value the user can see and fill in, but not without one of [NEEDED].
     */
    private fun usable(slot: Slot): Boolean {
        val v = values(slot.payload) ?: return false
        if (v.missing.isEmpty()) return true
        val stored = slot.recordId != 0L || (v.value("savedId") as? Long ?: 0L) != 0L || v.value("existing") != null
        return !stored && v.missing.none { it in NEEDED }
    }

    /** Which record it is, whether the form was loaded, and what a final invoice deducts: nobody would see that it is missing. */
    private val NEEDED = setOf("savedId", "existing", "current", "loaded", "draftLoaded", "done", "deductions", "invoiceKind")

    /** What the question page says about missing values, null if there are none. */
    internal fun missingText(slot: Slot): String? {
        val m = missing(slot).orEmpty()
        return listOfNotNull("Die Positionen konnten nicht gemerkt werden. Bitte geben Sie sie neu ein.".takeIf { "lines" in m },
            "Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder.".takeIf { (m - "lines").isNotEmpty() }).joinToString(" ").ifEmpty { null }
    }

    /**
     * The same input? The bytes alone do not say so: a text that was typed and removed again is another empty text than the
     * one the form started with, and is written differently. What can't be read counts as different, so it is kept.
     */
    fun sameInput(a: ByteArray?, b: ByteArray?): Boolean {
        if (a == null || b == null) return a === b
        if (a.contentEquals(b)) return true
        val (x, y) = listOf(a, b).map { p -> values(p)?.takeIf { it.missing.isEmpty() }?.all ?: return false }
        return x.keys == y.keys && x.all { (k, v) -> arrayOf(v).contentDeepEquals(arrayOf(y[k])) }
    }

    /**
     * Up to 771 a new receipt that was only opened left a slot. It goes without a question, but only if every single value is
     * the one an empty receipt starts with, and the date is the day it was kept; anything else, or anything unknown, is offered.
     */
    fun nothingEntered(slot: Slot): Boolean {
        if (slot.type != "expense" || slot.recordId != 0L) return false
        if (missing(slot)?.isEmpty() != true) return false
        val values = unpackAll(slot.payload) ?: return false
        val day = Instant.ofEpochMilli(slot.savedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        return values.isNotEmpty() && values.all { (key, packed) ->
            val v = (packed as? Array<*>)?.getOrNull(1)
            when (key.substringBeforeLast(':').substringAfterLast('.')) {
                "supplier", "receiptNumber", "amountText", "note", "reason" -> v == ""
                "existing", "suggestion" -> v == null
                "corrections", "splitRows" -> v is List<*> && v.isEmpty()
                "date" -> v == day
                "rate" -> (v as? Enum<*>)?.name == "STANDARD"
                "category" -> (v as? Enum<*>)?.name == "FUEL"
                "paidWith" -> (v as? Enum<*>)?.name == "CASH"
                "loaded", "draftLoaded", "kleinunternehmer" -> true // set by the app, not by the user
                else -> false
            }
        }
    }

    /** Only plain value classes may be read back (no gadget classes from libraries). */
    private class SafeObjectInput(input: InputStream) : ObjectInputStream(input) {
        override fun resolveClass(desc: ObjectStreamClass): Class<*> {
            val n = desc.name.trimStart('[').removePrefix("L").removeSuffix(";")
            val ok = n.length <= 1 || n.startsWith("java.lang.") || n.startsWith("java.util.") || n.startsWith("java.time.") ||
                n.startsWith("java.math.") || n.startsWith("kotlin.") || n.startsWith("de.chc.rechnung.")
            if (!ok) throw java.io.InvalidClassException(desc.name, "not allowed in unfinished input")
            return super.resolveClass(desc)
        }

        /**
         * Java numbers a class by its fields and also by its functions, so an update that only adds a function would make kept input
         * unreadable. The number is ignored when the fields are the same, name by name and type by type. With other fields nothing
         * is guessed: a missing one would be read as empty or 0.
         */
        override fun readClassDescriptor(): ObjectStreamClass {
            val written = super.readClassDescriptor()
            if (!written.name.startsWith("de.chc.rechnung.")) return written
            val own = runCatching { ObjectStreamClass.lookup(Class.forName(written.name, false, javaClass.classLoader)) }.getOrNull() ?: return written
            fun fields(c: ObjectStreamClass) = c.fields.map { it.name to (it.typeString ?: it.typeCode.toString()) }
            return if (own.serialVersionUID != written.serialVersionUID && fields(own) == fields(written)) own else written
        }
    }

    fun savedAtText(at: Long): String =
        DateTimeFormatter.ofPattern("dd.MM.yyyy 'um' HH:mm 'Uhr'").format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
}

/** Rule 3: offered when a form with unfinished input is opened again. One short decision → a page with two buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnfinishedPrompt(slot: Unfinished.Slot, onBack: () -> Unit, onContinue: () -> Unit, onDiscard: () -> Unit, more: Int = 0, onNext: () -> Unit = {}) {
    val noun = Unfinished.TYPES[slot.type] ?: "Eingabe"
    val isNew = slot.recordId == 0L
    var confirm by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (isNew) "Angefangen: $noun" else "Nicht gespeicherte Änderungen") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (isNew) "Sie haben hier zuletzt am ${Unfinished.savedAtText(slot.savedAt)} etwas eingegeben und noch nicht gespeichert."
                        else "Ihre Änderungen vom ${Unfinished.savedAtText(slot.savedAt)} sind noch nicht gespeichert.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    remember(slot) { Unfinished.missingText(slot) }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    if (remember(slot) { Unfinished.losesLinks(slot) }) Text(
                        "In Kontor wurde inzwischen eine Sicherung wiederhergestellt. Kunde, Projekt oder Artikel übernehmen wir deshalb " +
                            "nicht aus Ihrer Eingabe – bitte prüfen Sie diese Felder.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { FitText("Weiter bearbeiten", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { confirm = true }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { FitText(if (isNew) "Neu beginnen" else "Änderungen verwerfen") }
                    if (more > 0) {
                        Text("Weitere nicht gespeicherte Eingaben: $more", style = MaterialTheme.typography.bodyLarge)
                        OutlinedButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { FitText("Die nächste ansehen") }
                    }
                }
            }
        }
    }
    if (confirm) LoudConfirmDialog(
        title = if (isNew) "Eingaben verwerfen?" else "Änderungen verwerfen?",
        confirmLabel = if (isNew) "Verwerfen und neu beginnen" else "Änderungen verwerfen",
        onConfirm = { confirm = false; onDiscard() },
        onDismiss = { confirm = false }
    ) {
        CannotBeUndone()
        Text(if (isNew) "Was Sie hier angefangen haben, wird gelöscht." else "Es gilt wieder der zuletzt gespeicherte Stand.")
    }
}
