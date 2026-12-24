package de.chc.rechnung.belege

import de.chc.rechnung.data.FileLimits
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.TaxRateType
import de.chc.verbund.StrictReads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Storing and deleting receipts / bank statements with their files. */
object Belege {

    const val DIR = "belege"

    /** What the user attached: a photo (already decoded and downscaled) or a PDF/image file to copy as-is. */
    sealed class Attachment {
        class Image(val bitmap: Bitmap) : Attachment()
        class FileUri(val uri: Uri, val extension: String) : Attachment()
    }

    fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }
    fun file(context: Context, name: String) = File(dir(context), name)

    private fun store(context: Context, base: String, a: Attachment): String {
        val name = when (a) {
            is Attachment.Image -> "$base.jpg"
            is Attachment.FileUri -> "$base.${a.extension}"
        }
        val f = file(context, name)
        when (a) {
            is Attachment.Image -> FileOutputStream(f).use { a.bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            is Attachment.FileUri -> {
                val whole = context.contentResolver.openInputStream(a.uri)!!.use { input -> FileOutputStream(f).use { FileLimits.copyCapped(input, it, FileLimits.ATTACHMENT) } }
                if (!whole) { f.delete(); throw IllegalArgumentException(FileLimits.tooLarge(FileLimits.ATTACHMENT)) }
            }
        }
        return name
    }

    /** One changed booking field of an exported receipt. */
    data class Change(val field: String, val label: String, val old: String, val new: String)

    /** Thrown when an exported receipt's booking fields change without a reason; the screen asks for one and saves again. */
    class ReasonRequired(val changes: List<Change>) : Exception("Für diese Änderung ist eine kurze Begründung nötig.")

    /** Thrown when deleting an exported receipt. */
    class Locked(message: String) : Exception(message)

    private val dmy = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun fieldLabel(field: String) = when (field) {
        "date" -> "Datum"; "supplier" -> "Lieferant"; "gross" -> "Betrag"; "taxRate" -> "MwSt.-Satz"; "category" -> "Kategorie"
        "paidWith" -> "Bezahlt mit"; "receiptNumber" -> "Belegnummer"; "fileName" -> "Foto/Datei"; "lines" -> "Aufteilung"; else -> field
    }

    /** Booking fields (Level B item 3): what the tax advisor received. The note is not one of them. */
    fun bookingChanges(old: Expense, new: Expense): List<Change> = buildList {
        fun add(field: String, label: String, a: String, b: String) { if (a != b) add(Change(field, label, a, b)) }
        add("date", "Datum", old.date.format(dmy), new.date.format(dmy))
        add("supplier", "Lieferant", old.supplier, new.supplier)
        add("gross", "Betrag", "%.2f €".format(java.util.Locale.GERMANY, old.gross), "%.2f €".format(java.util.Locale.GERMANY, new.gross))
        add("taxRate", "MwSt.-Satz", "${(old.taxRate.rate * 100).toInt()} %", "${(new.taxRate.rate * 100).toInt()} %")
        add("category", "Kategorie", old.categoryEnum.label, new.categoryEnum.label)
        add("paidWith", "Bezahlt mit", old.paidWithEnum.label, new.paidWithEnum.label)
        add("receiptNumber", "Belegnummer", old.receiptNumber, new.receiptNumber)
    }

    /**
     * Saves [e]; a new [attachment] replaces the previous file. Returns the id.
     * Level B: once the receipt was exported ([Expense.exportedAt]), changed booking fields and a new photo/file need a
     * [reason] ([ReasonRequired] otherwise) and are logged as [ExpenseCorrection]s; the old photo/file is then kept.
     */
    suspend fun saveExpense(app: RechnungApp, e: Expense, attachment: Attachment?, reason: String? = null, lines: List<ExpenseLine>? = null): Long = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.expenseDao()
        val lineDao = app.database.expenseLineDao()
        // 37: [lines] null = split unchanged; fewer than two = a plain receipt (Expense fields only).
        val newLines = lines?.takeIf { it.size >= 2 }
        if (newLines != null) require(sameCents(newLines.sumOf { it.gross }, e.gross)) { "Die Teilbeträge ergeben nicht den Gesamtbetrag." }
        val before = if (e.id != 0L) dao.getById(e.id) else null
        val oldLines = if (before != null) lineDao.forExpense(before.id) else emptyList()
        val locked = before?.exportedAt != null
        val linesChanged = lines != null && splitText(oldLines) != splitText(newLines.orEmpty())
        val changes = if (!locked) emptyList() else bookingChanges(before!!, e) +
            listOfNotNull(attachment?.let { Change("fileName", "Foto/Datei", before.fileName ?: "keine", "neue Datei") }) +
            listOfNotNull(if (linesChanged) Change("lines", "Aufteilung", splitText(oldLines).ifBlank { "keine" }, splitText(newLines.orEmpty()).ifBlank { "keine" }) else null)
        if (changes.isNotEmpty() && reason.isNullOrBlank()) throw ReasonRequired(changes)
        // The corrections come first: Kontor accepts a change to an exported receipt only when it is already logged.
        val logged = if (changes.isEmpty()) null else attachment?.let { store(app, "beleg_${e.id}_${System.currentTimeMillis()}", it) }
        if (changes.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val device = BelegeHost.deviceId(app)
            for (c in changes) dao.insertCorrection(ExpenseCorrection(expenseId = e.id, field = c.field, oldValue = c.old,
                newValue = if (c.field == "fileName") logged ?: c.new else c.new, at = now, device = device, reason = reason!!.trim()))
        }
        // The export mark is never undone by a stale copy from the screen.
        val id = dao.upsert(if (before == null) e else e.copy(exportedAt = before.exportedAt, fileName = if (locked) before.fileName else e.fileName))
            .let { if (e.id != 0L) e.id else it }
        if (lines != null && (!locked || linesChanged)) {
            lineDao.deleteFor(id)
            if (newLines != null) lineDao.insertAll(newLines.map { it.copy(id = 0, expenseId = id) })
        }
        if (attachment != null) {
            val old = dao.getById(id)?.fileName
            // 771: a new receipt whose file cannot be stored does not stay, or a second try would make a second one.
            // In the Belege app the file only reaches Kontor with the second upsert, so that one belongs in here too.
            var name = logged
            try {
                if (name == null) name = store(app, "beleg_${id}_${System.currentTimeMillis()}", attachment)
                dao.upsert((dao.getById(id) ?: error("Der Beleg wurde nicht gefunden.")).copy(fileName = name))
            } catch (e: Exception) {
                if (before == null) withContext(kotlinx.coroutines.NonCancellable) {
                    runCatching { lineDao.deleteFor(id); dao.delete(id) }
                    name?.let { file(app, it).delete() }
                }
                throw e
            }
            // An exported receipt keeps its original file (the tax advisor has it); otherwise the old one goes.
            if (old != null && old != name && !locked) file(app, old).delete()
        }
        id
    }

    /** Deletes a receipt and its file. An exported receipt can't be deleted ([Locked]) – except practice data ([force]). */
    suspend fun deleteExpense(app: RechnungApp, id: Long, force: Boolean = false) = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.expenseDao()
        val e = dao.getById(id) ?: return@withContext
        if (e.exportedAt != null && !force) throw Locked("Dieser Beleg wurde schon an den Steuerberater gegeben und kann nicht gelöscht werden. Ändern Sie ihn stattdessen – die Änderung wird mit Begründung festgehalten.")
        e.fileName?.let { file(app, it).delete() }
        if (force) dao.corrections(id).mapNotNull { c -> c.oldValue.takeIf { c.field == "fileName" } }.forEach { file(app, it).delete() }
        dao.deleteCorrections(id)
        app.database.expenseLineDao().deleteFor(id)
        dao.delete(id)
    }

    suspend fun saveStatement(app: RechnungApp, s: BankStatement, attachment: Attachment?): Long = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankStatementDao()
        var row = s
        if (attachment != null) {
            val name = store(app, "kontoauszug_%04d-%02d_${System.currentTimeMillis()}".format(s.year, s.month), attachment)
            if (s.fileName.isNotBlank() && s.fileName != name) file(app, s.fileName).delete()
            row = s.copy(fileName = name)
        }
        require(row.fileName.isNotBlank()) { "Bitte eine Datei wählen." }
        dao.upsert(row).let { if (row.id != 0L) row.id else it }
    }

    suspend fun deleteStatement(app: RechnungApp, id: Long) = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankStatementDao()
        dao.getById(id)?.fileName?.let { file(app, it).delete() }
        dao.delete(id)
    }

    // ------------------------------------------------------------ pure helpers (unit-tested)

    private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP)
    private fun num(v: BigDecimal) = money(v).toPlainString().replace('.', ',')

    private fun sameCents(a: Double, b: Double) = Math.round(a * 100) == Math.round(b * 100)

    /** Short text of a split for the correction log, e.g. "19 % Werkzeug & Geräte 40,00 € + 7 % Material … 10,70 €". */
    fun splitText(lines: List<ExpenseLine>): String = lines.joinToString(" + ") {
        "${(it.taxRate.rate * 100).toInt()} % ${it.categoryEnum.label} " + "%.2f €".format(java.util.Locale.GERMANY, it.gross)
    }

    /**
     * 37: the bookable parts of a receipt – the receipt itself, or one copy per line of a split receipt (same id, date,
     * supplier, number, payment and file; gross, rate and category of the line). Exports book these parts.
     */
    fun parts(e: Expense, lines: List<ExpenseLine>): List<Expense> =
        if (lines.size < 2) listOf(e) else lines.map { e.copy(gross = it.gross, taxRate = it.taxRate, category = it.category) }

    /** Net and input tax of a gross amount (0 tax if not deductible or 0 %). */
    fun split(e: Expense): Pair<BigDecimal, BigDecimal> {
        val gross = money(BigDecimal.valueOf(e.gross))
        val rate = BigDecimal.valueOf(e.taxRate.rate)
        if (!e.inputTaxDeductible || rate.signum() == 0) return gross to BigDecimal.ZERO.setScale(2)
        val net = gross.divide(BigDecimal.ONE + rate, 2, RoundingMode.HALF_UP)
        return net to (gross - net)
    }

    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9ÄÖÜäöüß _-]"), "").trim().replace(' ', '_').take(40)

    /** Name of a receipt file inside the export ZIP, e.g. "Belege/2026-02-03_TEST_Tankstelle_12.jpg". */
    fun exportName(e: Expense): String =
        "Belege/${e.date}_${safe(e.supplier).ifBlank { "Beleg" }}_${e.id}." + (e.fileName?.substringAfterLast('.', "jpg") ?: "jpg")

    fun exportName(s: BankStatement): String =
        "Kontoauszuege/%04d-%02d_%s_%d.%s".format(s.year, s.month, safe(s.accountLabel).ifBlank { "Konto" }, s.id, s.fileName.substringAfterLast('.', "pdf"))

    private fun text(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    /** Level B: corrections made after an export – so the tax advisor sees what changed since he got the receipt. */
    fun correctionsCsv(list: List<Expense>, corrections: List<ExpenseCorrection>): String = buildString {
        val byId = list.associateBy { it.id }
        val tFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        append("Korrigiert am;Beleg (Datum);Lieferant;Feld;Alter Wert;Neuer Wert;Grund;Gerät\r\n")
        for (c in corrections) {
            val e = byId[c.expenseId] ?: continue
            append(listOf(
                java.time.Instant.ofEpochMilli(c.at).atZone(java.time.ZoneId.systemDefault()).format(tFmt), e.date.format(dFmt), text(e.supplier),
                text(fieldLabel(c.field)), text(c.oldValue), text(c.newValue), text(c.reason), text(c.device),
            ).joinToString(";")).append("\r\n")
        }
    }

    /** One row per booked part; a split receipt gives one row per VAT rate / account, marked "Teil 1 von 2" etc. */
    fun expensesCsv(list: List<Expense>, lines: Map<Long, List<ExpenseLine>> = emptyMap()): String = buildString {
        append("Datum;Lieferant;Belegnummer;Kategorie;Steuersatz;Brutto;Netto;Vorsteuer;Bezahlt mit;Notiz;Datei;Aufteilung\r\n")
        for (whole in list) for ((i, e) in parts(whole, lines[whole.id].orEmpty()).withIndex()) {
            val n = lines[whole.id].orEmpty().size
            val (net, tax) = split(e)
            append(listOf(
                e.date.format(dFmt), text(e.supplier), text(e.receiptNumber), text(e.categoryEnum.label),
                "${(e.taxRate.rate * 100).toInt()} %" + if (!e.inputTaxDeductible) " (kein Vorsteuerabzug)" else "",
                num(BigDecimal.valueOf(e.gross)), num(net), num(tax), text(e.paidWithEnum.label), text(e.note),
                if (e.fileName != null) text(exportName(e)) else "kein Foto",
                if (n >= 2) "Teil ${i + 1} von $n" else "",
            ).joinToString(";")).append("\r\n")
        }
    }

    /** Months of [from]..[to] (whole or partial) that have no bank statement – shown in Liesmich and the check. */
    fun monthsWithoutStatement(statements: List<BankStatement>, from: LocalDate, to: LocalDate): List<YearMonth> {
        val have = statements.map { YearMonth.of(it.year, it.month) }.toSet()
        val out = mutableListOf<YearMonth>()
        var m = YearMonth.from(from)
        while (!m.isAfter(YearMonth.from(to))) { if (m !in have) out += m; m = m.plusMonths(1) }
        return out
    }

    fun statementsIn(statements: List<BankStatement>, from: LocalDate, to: LocalDate) =
        statements.filter { val ym = YearMonth.of(it.year, it.month); !ym.isBefore(YearMonth.from(from)) && !ym.isAfter(YearMonth.from(to)) }

    fun monthLabel(m: YearMonth) = "%02d/%d".format(m.monthValue, m.year)

    val RATES = listOf(TaxRateType.STANDARD, TaxRateType.REDUCED, TaxRateType.ZERO)
}
