package de.chc.kontor.verwaltung

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.chc.kontor.desktop.changes.ChangeFile
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.PcDevice
import de.chc.kontor.desktop.changes.PendingStore
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.domain.CustomerImport
import de.chc.kontor.desktop.domain.DataCheck
import de.chc.kontor.desktop.domain.PcExportLog
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandException
import de.chc.kontor.desktop.stand.StandFile
import de.chc.kontor.desktop.stand.StandStore
import java.io.File
import java.time.LocalDateTime

/** Verwaltung areas (D-W16): checking and keeping master data – no documents, no printing (that is Büro). */
enum class VArea(val label: String) {
    CHECK("Prüfen"), CUSTOMERS("Kunden"), PRODUCTS("Artikel"), SETTINGS("Einstellungen"), DEVICES("Geräte"), CHANGES("Änderungen"),
}

/** Hooks to the platform (file dialogs). Screens never call AWT directly, so they render headless in tests. */
interface VPlatform {
    fun pickStandFile(): File? = null
    fun pickCsvFile(): File? = null
    fun pickChangeFile(): File? = null
    fun saveBytes(suggestedName: String, bytes: ByteArray): File? = null
}

object NoVPlatform : VPlatform

class PendingStandFile(val name: String, val bytes: ByteArray, val encrypted: Boolean)

/** One TEST-simulator run shown in its dialog. */
class SimRun(val sim: TabletSimulator, val content: ChangeFile.Content, val steps: List<TabletSimulator.Step>)

/**
 * State of Kontor Verwaltung. Same Stand store, same PC device id and same pending changes as Büro (one PC = one
 * sender for the tablet, D-W16): what is changed here shows up in Büro's „Änderungen“ and the other way round.
 */
class VState(val store: StandStore = StandStore(), private val fixedNow: LocalDateTime? = null) {
    val now: LocalDateTime get() = fixedNow ?: LocalDateTime.now()

    var stand by mutableStateOf<Stand?>(null); private set
    /** The Stand with this PC's changes laid over it – what every screen shows. */
    var view by mutableStateOf<Stand?>(null); private set
    var checks by mutableStateOf<List<DataCheck.Finding>>(emptyList()); private set
    var area by mutableStateOf(VArea.CHECK)
    var pendingFile by mutableStateOf<PendingStandFile?>(null); private set
    var error by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var recent by mutableStateOf(runCatching { store.list() }.getOrDefault(emptyList())); private set

    val pcDeviceId: String = runCatching { PcDevice.id(store.home) }.getOrDefault("pc-unbekannt")
    var session by mutableStateOf<ChangeSession?>(null); private set
    var standBytes: ByteArray? = null; private set
    var standPassword: String? = null; private set
    var tick by mutableStateOf(0); private set
    var decisionDue by mutableStateOf(false)
    var pendingLocked by mutableStateOf(false); private set
    var lastChangeFile by mutableStateOf<ByteArray?>(null)
    var simRun by mutableStateOf<SimRun?>(null)

    /** PC export log (shared with Büro); Verwaltung's own lines stay on this PC. */
    val exportLog = PcExportLog(store.home)

    // ---- customers screen
    var selected by mutableStateOf<Set<Long>>(emptySet())
    /** Customers named by a „Prüfen“ finding: the list shows only these until cleared. */
    var focus by mutableStateOf<List<Long>?>(null)
    var editCustomer by mutableStateOf<Long?>(null)   // 0 = new
    var bulkEdit by mutableStateOf(false)
    var mergeDialog by mutableStateOf(false)
    var importPreview by mutableStateOf<CustomerImport.Preview?>(null)
    // ---- products screen
    var editProduct by mutableStateOf<Long?>(null)    // 0 = new

    var showHelp by mutableStateOf(runCatching { store.readPref("help") != "false" }.getOrDefault(true))
    fun setHelp(v: Boolean) { showHelp = v; runCatching { store.writePref("help", v.toString()) } }
    var legibleOverride by mutableStateOf<Boolean?>(runCatching { store.readPref("legible")?.toBooleanStrictOrNull() }.getOrNull())
    val legible: Boolean get() = legibleOverride ?: (stand?.settings?.legibleFont ?: false)

    // ------------------------------------------------------------------------------------------- opening
    fun pick(file: File) = pick(file.name, file.readBytes())

    fun pick(name: String, bytes: ByteArray) {
        error = null
        val enc = StandFile.isEncrypted(bytes)
        pendingFile = PendingStandFile(name, bytes, enc)
        if (!enc) open(null)
    }

    fun cancelPending() { pendingFile = null; error = null }

    fun open(password: String?): Boolean {
        val p = pendingFile ?: return false
        return try {
            val s = Stand.open(StandFile.read(p.bytes, password), store.tmpDir)
            runCatching { store.keep(p.bytes, s, p.name) }
            show(s, p.bytes, password)
            pendingFile = null
            recent = runCatching { store.list() }.getOrDefault(emptyList())
            true
        } catch (e: StandException) {
            error = e.message; false
        } catch (e: Exception) {
            error = "Die Datei konnte nicht geöffnet werden: ${e.message}"; false
        }
    }

    fun openBytes(name: String, bytes: ByteArray, password: String?) {
        pendingFile = PendingStandFile(name, bytes, StandFile.isEncrypted(bytes))
        open(password)
    }

    fun show(s: Stand, bytes: ByteArray?, password: String?) {
        stand = s; standBytes = bytes; standPassword = password
        pendingLocked = false; simRun = null; editCustomer = null; editProduct = null; bulkEdit = false; mergeDialog = false; importPreview = null
        selected = emptySet(); focus = null
        val cs = try { ChangeSession(s, PendingStore(store.home, password), pcDeviceId) }
            catch (e: PendingStore.Locked) { pendingLocked = true; null }
            catch (e: PendingStore.Unreadable) { message = e.message; null } catch (e: Exception) { null }
        session = cs
        val notes = mutableListOf<String>()
        if (cs != null) {
            runCatching { cs.reconcile() }.getOrNull()?.let { r ->
                if (r.applied > 0) notes += "Das Tablet hat ${if (r.applied == 1) "1 Änderung" else "${r.applied} Änderungen"} vom PC übernommen."
                if (r.keptTablet.isNotEmpty()) notes += "Am Tablet wurde inzwischen anders geändert – dort gilt die Angabe des Tablets:\n" + r.keptTablet.joinToString("\n") { "• $it" }
                if (r.discarded.isNotEmpty()) notes += "Nicht mehr übernommen (am Tablet gelöscht):\n" + r.discarded.joinToString("\n") { "• $it" }
            }
            decisionDue = cs.needsDecision && cs.pending.unsent > 0
        }
        recompute()
        if (notes.isNotEmpty()) message = notes.joinToString("\n\n")
        area = VArea.CHECK
    }

    private fun recompute() {
        val s = stand ?: return
        val v = session?.overlaid() ?: s
        view = v
        checks = DataCheck.run(v, session?.pending, now)
        tick++
    }

    fun refresh() { runCatching { session?.reload() }; recompute() }

    fun change(block: (ChangeSession) -> Unit) {
        val s = session ?: return
        try { block(s) } catch (e: Exception) { message = "Das hat nicht geklappt: ${e.message}" }
        refresh()
    }

    fun unlockPending(old: String): Boolean {
        val s = stand ?: return false
        if (!PendingStore(store.home, standPassword).unlock(ChangeSession.tabletKeyOf(s), old)) return false
        show(s, standBytes, standPassword); return true
    }

    fun wipePending() {
        val s = stand ?: return
        PendingStore(store.home, standPassword).wipe(ChangeSession.tabletKeyOf(s))
        show(s, standBytes, standPassword)
    }

    fun close() {
        stand = null; view = null; session = null; standBytes = null; standPassword = null; checks = emptyList()
        decisionDue = false; pendingLocked = false; simRun = null; selected = emptySet(); focus = null
    }

    fun goCustomers(ids: List<Long>) { area = VArea.CUSTOMERS; focus = ids; selected = ids.toSet() }

    // ------------------------------------------------------------------------------------------- change file
    /** Writes the change file (encrypted with the Stand's password) and lets the user save it. */
    fun saveChangeFile(platform: VPlatform, app: String = "Kontor ${BuildInfo.APP} ${BuildInfo.VERSION}"): Boolean {
        val s = session ?: return false
        if (s.pending.isEmpty) { message = "Es gibt keine Änderungen fürs Tablet."; return false }
        return try {
            val w = ChangeFile.write(s, PcDevice.label(), app, standPassword)
            val f = platform.saveBytes(w.fileName, w.bytes) ?: return false
            lastChangeFile = w.bytes
            change { it.markSent(w.id) }
            runCatching { exportLog.record("Änderungsdatei gespeichert (PC, Verwaltung)", "${w.fileName} → ${f.absolutePath} · ${w.changes} Änderungen", w.bytes) }
            message = "Änderungsdatei gespeichert:\n${f.absolutePath}\n\nBringen Sie sie wie den Stand zum Tablet und spielen Sie sie dort unter " +
                "Optionen → PC → „Änderungen vom PC übernehmen“ ein. Danach einen neuen Stand bereitstellen."
            true
        } catch (e: Exception) {
            message = "Die Änderungsdatei konnte nicht geschrieben werden: ${e.message}"; false
        }
    }

    fun startSim(fileBytes: ByteArray?, conflict: Boolean) {
        val bytes = standBytes ?: run { message = "Der Stand liegt nicht mehr im Speicher – bitte neu öffnen."; return }
        fileBytes ?: return
        try {
            val p = TabletSimulator.prepare(bytes, standPassword, store.tmpDir, session!!.original, fileBytes, conflict)
            simRun = SimRun(p.sim, p.content, p.steps)
        } catch (e: ChangeFile.NotAChangeFile) { message = e.message
        } catch (e: TabletSimulator.NoConflictPossible) { message = e.message
        } catch (e: IllegalArgumentException) { message = e.message
        } catch (e: Exception) { message = "Der Simulator konnte die Datei nicht einspielen: ${e.message}" }
    }

    fun finishSim(run: SimRun, takePc: Set<String>) {
        simRun = null
        try {
            val r = run.sim.apply(run.content, takePc)
            openBytes(r.fileName, r.standBytes, standPassword)
            val after = message
            message = "TEST-Tablet hat eingespielt und einen neuen Stand erzeugt:\n" + r.summary.joinToString("\n") { "• $it" } + (after?.let { "\n\n$it" } ?: "")
        } catch (e: Exception) { message = "Der Simulator ist gescheitert: ${e.message}" }
    }
}
