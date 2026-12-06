package de.chc.kontor.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
}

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
            show(s)
            pending = null
            recent = runCatching { store.list() }.getOrDefault(emptyList())
            true
        } catch (e: StandException) {
            error = e.message; false
        } catch (e: Exception) {
            error = "Die Datei konnte nicht geöffnet werden: ${e.message}"; false
        }
    }

    fun show(s: Stand) {
        listNav = null
        stand = s
        logic = StandLogic(s, today)
        area = Area.HOME
        selectedInvoice = null; selectedCustomer = null; selectedOffer = null; selectedOrder = null; selectedExpense = null; selectedReceived = null
    }

    fun close() { stand = null; logic = null; pending = null; error = null }

    /** Jump from Home / customer detail to a record. */
    fun goInvoice(id: Long) { area = Area.INVOICES; selectedInvoice = id }
    fun goCustomer(id: Long) { area = Area.CUSTOMERS; selectedCustomer = id }
    fun goOffer(id: Long) { area = Area.OFFERS; selectedOffer = id }
    fun goOrder(id: Long) { area = Area.ORDERS; selectedOrder = id }
}
