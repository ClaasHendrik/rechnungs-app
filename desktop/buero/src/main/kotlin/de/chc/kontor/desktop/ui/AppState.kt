package de.chc.kontor.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.PcDevice
import de.chc.kontor.desktop.changes.PendingStore
import de.chc.kontor.desktop.domain.StandLogic
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandException
import de.chc.kontor.desktop.stand.StandFile
import de.chc.kontor.desktop.stand.StandStore
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** Navigation entries – same names and order as the tablet's rail (handover: "looks and speaks like the tablet"). */
enum class Area(val label: String) {
    HOME("Home"), INVOICES("Rechnungen"), PAYMENTS("Zahlungen"), OFFERS("Angebote"), ORDERS("Aufträge"), CUSTOMERS("Kunden"),
    PRODUCTS("Artikel & Leistungen"), BELEGE("Belege & Ausgaben"), RECEIVED("E-Rechnungen"), EXPORT("Steuerberater"),
    /** Level B: the PC's changes waiting for the tablet. */
    CHANGES("Änderungen"),
}

/** A receipt file waiting to become a Beleg (picked, dropped, found in the watched folder or scanned). */
class IncomingFile(val name: String, val bytes: ByteArray, val source: String, val folderKey: String? = null)

/** A file picked but not yet opened (waiting for the password). */
class PendingFile(val name: String, val bytes: ByteArray, val encrypted: Boolean)

class AppState(
    val store: StandStore = StandStore(),
    /** Fixed "today" for screenshots/tests; null = real date. */
    private val fixedToday: LocalDate? = null,
    private val fixedNow: LocalDateTime? = null,
) {
    var stand by mutableStateOf<Stand?>(null); private set
    var logic by mutableStateOf<StandLogic?>(null); private set
    var area by mutableStateOf(Area.HOME)
    var pending by mutableStateOf<PendingFile?>(null); private set
    var error by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var recent by mutableStateOf(runCatching { store.list() }.getOrDefault(emptyList())); private set

    /** Selection per area (id of the record shown in the detail pane). */
    var selectedInvoice by mutableStateOf<Long?>(null)
    var selectedCustomer by mutableStateOf<Long?>(null)
    var selectedOffer by mutableStateOf<Long?>(null)
    var selectedOrder by mutableStateOf<Long?>(null)
    var selectedExpense by mutableStateOf<Long?>(null)
    var selectedReceived by mutableStateOf<Long?>(null)
    var searchRequest by mutableStateOf(0)
    /** Documents of the record in the detail pane – what Ctrl+P prints. */
    var currentDocs: List<de.chc.kontor.desktop.documents.Doc> = emptyList()

    /** PC export log (A9). */
    val exportLog = de.chc.kontor.desktop.domain.PcExportLog(store.home)

    /** Font "Besonders gut lesbar" (A8): null = follow the tablet's setting in the Stand; true/false = PC switch. */
    var legibleOverride by mutableStateOf<Boolean?>(runCatching { store.readPref("legible")?.toBooleanStrictOrNull() }.getOrNull())
    val legible: Boolean get() = legibleOverride ?: (stand?.settings?.legibleFont ?: false)
    fun setLegible(v: Boolean?) { legibleOverride = v; runCatching { store.writePref("legible", v?.toString()) } }

    /** A8: one-line help under each screen title; on by default, switchable (PC preference). */
    var showHelp by mutableStateOf(runCatching { store.readPref("help") != "false" }.getOrDefault(true))
    fun setHelp(v: Boolean) { showHelp = v; runCatching { store.writePref("help", v.toString()) } }

    /** A8: arrow keys ↑ ↓ move the selection in the list of the current screen (set by that screen while composed). */
    class ListNav(val ids: List<Long>, val current: Long?, val select: (Long) -> Unit)
    var listNav: ListNav? = null
    fun moveSelection(delta: Int): Boolean {
        val n = listNav ?: return false
        if (n.ids.isEmpty()) return false
        val i = n.ids.indexOf(n.current)
        val next = if (i < 0) (if (delta > 0) 0 else n.ids.lastIndex) else (i + delta).coerceIn(0, n.ids.lastIndex)
        n.select(n.ids[next]); return true
    }

    val today: LocalDate get() = fixedToday ?: LocalDate.now()
    val now: LocalDateTime get() = fixedNow ?: LocalDateTime.now()

    fun pick(file: File) = pick(file.name, file.readBytes())

    fun pick(name: String, bytes: ByteArray) {
        error = null
        val enc = StandFile.isEncrypted(bytes)
        pending = PendingFile(name, bytes, enc)
        if (!enc) open(null)
    }

    fun cancelPending() { pending = null; error = null }

    /** Opens the pending file with [password]; on success the Stand is kept on this PC (last 5). */
    fun open(password: String?): Boolean {
        val p = pending ?: return false
        return try {
            val s = Stand.open(StandFile.read(p.bytes, password), store.tmpDir)
            runCatching { store.keep(p.bytes, s, p.name) }
            show(s, p.bytes, password)
            pending = null
            recent = runCatching { store.list() }.getOrDefault(emptyList())
            true
        } catch (e: StandException) {
            error = e.message; false
        } catch (e: Exception) {
            error = "Die Datei konnte nicht geöffnet werden: ${e.message}"; false
        }
    }

    // ------------------------------------------------------------------------------------------- Level B
    val pcDeviceId: String = runCatching { PcDevice.id(store.home) }.getOrDefault("pc-unbekannt")
    var session by mutableStateOf<ChangeSession?>(null); private set
    /** Bytes and password of the open Stand – memory only (change file encryption, TEST simulator). */
    var standBytes: ByteArray? = null; private set
    var standPassword: String? = null; private set
    /** Bumped on every change so screens recompose. */
    var changeTick by mutableStateOf(0); private set
    /** True while the dialog „senden / behalten / verwerfen“ is due (newer Stand, unsent changes). */
    var decisionDue by mutableStateOf(false)
    var receiptInbox by mutableStateOf<List<IncomingFile>>(emptyList())
    /** Receipt whose form is open: an incoming file (new) or null. */
    var receiptForm by mutableStateOf<IncomingFile?>(null)
    var editCustomer by mutableStateOf<Long?>(null)   // 0 = new
    var editExpense by mutableStateOf<Long?>(null)
    /** Last change file written (memory only) – the TEST simulator's default input. */
    var lastChangeFile by mutableStateOf<ByteArray?>(null)
    /** Open TEST-simulator run (dialog). */
    var simRun by mutableStateOf<SimRun?>(null)
    var watchFolder by mutableStateOf(runCatching { store.readPref("watchFolder") }.getOrNull()?.takeIf { it.isNotBlank() })
        private set


    private val forward: (String) -> Unit = { line -> session?.let { s -> runCatching { s.addLogLines(listOf(line)); changeTick++ } } }

    init {
        exportLog.listener = forward
    }

    /** An export-log line that stays on this PC (not sent to the tablet). */
    fun logLocally(action: String, detail: String, bytes: ByteArray?) {
        synchronized(exportLog) { exportLog.listener = null; try { exportLog.record(action, detail, bytes) } finally { exportLog.listener = forward } }
    }

    fun setWatchFolder(dir: File?) { watchFolder = dir?.absolutePath; runCatching { store.writePref("watchFolder", dir?.absolutePath ?: "") } }

    private val folderRegistry get() = File(store.home, "Aenderungen/ordner-uebernommen.txt")
    private fun folderKey(f: File) = f.absolutePath + "|" + f.length() + "|" + f.lastModified()
    private fun knownKeys(): Set<String> = runCatching { folderRegistry.readLines().toSet() }.getOrDefault(emptySet())
    private fun rememberDone(key: String?) {
        if (key == null) return
        runCatching { folderRegistry.parentFile.mkdirs(); folderRegistry.appendText(key + "\n") }
    }

    /** Watched folder (receipt way 3): new PDF/JPG/PNG files go to the inbox. Called by a timer while a Stand is open. */
    fun pollWatchFolder() {
        val dir = watchFolder?.let(::File)?.takeIf { it.isDirectory } ?: return
        if (session == null) return
        val known = knownKeys() + receiptInbox.mapNotNull { it.folderKey }
        val fresh = dir.listFiles().orEmpty().filter { it.isFile && it.extension.lowercase() in ChangeSession.FILE_TYPES }
            .filter { System.currentTimeMillis() - it.lastModified() > 2000 }   // still being written by the scanner app
            .filter { folderKey(it) !in known }.sortedBy { it.lastModified() }
        if (fresh.isEmpty()) return
        addIncoming(fresh.map { IncomingFile(it.name, it.readBytes(), "Ordner", folderKey(it)) })
    }

    fun addIncoming(files: List<IncomingFile>) {
        val ok = files.filter { it.name.substringAfterLast('.', "").lowercase() in ChangeSession.FILE_TYPES }
        if (ok.size < files.size) message = "Nur Fotos (JPG, PNG) und PDFs können Belege werden. " +
            files.filterNot { it in ok }.joinToString(", ") { it.name } + " wurde nicht übernommen."
        if (ok.isEmpty()) return
        receiptInbox = receiptInbox + ok
        if (receiptForm == null) { area = Area.BELEGE; receiptForm = receiptInbox.first() }
    }

    /** The incoming file is done (became a Beleg) or set aside for good. */
    fun incomingDone(f: IncomingFile) {
        rememberDone(f.folderKey)
        receiptInbox = receiptInbox - f
        receiptForm = null
    }

    fun later() { receiptForm = null }

    /** Re-reads the overlay after every change. */
    fun refresh() {
        val s = session ?: return
        runCatching { s.reload() }
        logic = StandLogic(s.overlaid(), today)
        changeTick++
    }

    fun change(block: (ChangeSession) -> Unit) {
        val s = session ?: return
        try { block(s) } catch (e: Exception) { message = "Das hat nicht geklappt: ${e.message}" }
        refresh()
    }

    /** Opens a Stand produced in memory (TEST simulator). */
    fun openBytes(name: String, bytes: ByteArray, password: String?) {
        pending = PendingFile(name, bytes, StandFile.isEncrypted(bytes))
        open(password)
    }

    fun show(s: Stand) = show(s, null, null)

    /** The PC's open changes are sealed with an older backup password (password changed on the tablet). */
    var pendingLocked by mutableStateOf(false); private set

    /** „Altes Passwort“: re-seal the open changes with the current password and continue. */
    fun unlockPending(oldPassword: String): Boolean {
        val s = stand ?: return false
        if (!PendingStore(store.home, standPassword).unlock(ChangeSession.tabletKeyOf(s), oldPassword)) return false
        show(s, standBytes, standPassword); return true
    }

    /** „Verwerfen“ when the old password is not known. */
    fun wipePending() {
        val s = stand ?: return
        PendingStore(store.home, standPassword).wipe(ChangeSession.tabletKeyOf(s))
        show(s, standBytes, standPassword)
    }

    fun show(s: Stand, bytes: ByteArray?, password: String?) {
        listNav = null
        stand = s
        standBytes = bytes; standPassword = password
        receiptForm = null; editCustomer = null; editExpense = null; simRun = null
        pendingLocked = false
        val cs = try {
            ChangeSession(s, PendingStore(store.home, password), pcDeviceId)
        } catch (e: PendingStore.Locked) {
            pendingLocked = true; null
        } catch (e: PendingStore.Unreadable) {
            message = e.message; null
        } catch (e: Exception) { null }
        session = cs
        val notes = mutableListOf<String>()
        if (cs != null) {
            val r = runCatching { cs.reconcile() }.getOrNull()
            if (r != null && (r.applied > 0 || r.keptTablet.isNotEmpty() || r.discarded.isNotEmpty())) {
                if (r.applied > 0) notes += "Das Tablet hat ${if (r.applied == 1) "1 Änderung" else "${r.applied} Änderungen"} vom PC übernommen."
                if (r.keptTablet.isNotEmpty()) notes += "Am Tablet wurde inzwischen anders geändert – dort gilt die Angabe des Tablets:\n" + r.keptTablet.joinToString("\n") { "• $it" }
                if (r.discarded.isNotEmpty()) notes += "Nicht mehr übernommen (am Tablet gelöscht):\n" + r.discarded.joinToString("\n") { "• $it" }
            }
            decisionDue = cs.needsDecision && cs.pending.unsent > 0
        }
        logic = StandLogic(cs?.overlaid() ?: s, today)
        changeTick++
        if (notes.isNotEmpty()) message = notes.joinToString("\n\n")
        area = Area.HOME
        selectedInvoice = null; selectedCustomer = null; selectedOffer = null; selectedOrder = null; selectedExpense = null; selectedReceived = null
    }

    fun close() { stand = null; logic = null; pending = null; error = null; session = null; standBytes = null; standPassword = null; receiptForm = null; decisionDue = false; simRun = null; pendingLocked = false }

    /** Jump from Home / customer detail to a record. */
    fun goInvoice(id: Long) { area = Area.INVOICES; selectedInvoice = id }
    fun goCustomer(id: Long) { area = Area.CUSTOMERS; selectedCustomer = id }
    fun goOffer(id: Long) { area = Area.OFFERS; selectedOffer = id }
    fun goOrder(id: Long) { area = Area.ORDERS; selectedOrder = id }
}
