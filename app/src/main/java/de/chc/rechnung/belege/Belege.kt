package de.chc.rechnung.belege

import de.chc.rechnung.data.FileLimits
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.ui.components.FormEntry
import de.chc.rechnung.ui.components.NeedsAnswer
import de.chc.rechnung.ui.components.merge
import de.chc.verbund.KontorBelegeContract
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
        try {
            when (a) {
                is Attachment.Image -> FileOutputStream(f).use { a.bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                is Attachment.FileUri -> {
                    val whole = context.contentResolver.openInputStream(a.uri)!!.use { input -> FileOutputStream(f).use { FileLimits.copyCapped(input, it, FileLimits.ATTACHMENT) } }
                    if (!whole) throw IllegalArgumentException(FileLimits.tooLarge(FileLimits.ATTACHMENT))
                }
            }
        } catch (t: Throwable) { f.delete(); throw t } // half a file is no file
        return name
    }

    private fun isStored(app: RechnungApp, a: Attachment, name: String): Boolean {
        val there = file(app, name).takeIf { it.isFile } ?: return false
        val mine = file(app, store(app, "vergleich_${System.nanoTime()}", a))
        return try { mine.length() == there.length() && mine.readBytes().contentEquals(there.readBytes()) } finally { mine.delete() }
    }

    /** One changed booking field of an exported receipt. */
    data class Change(val field: String, val label: String, val old: String, val new: String)

    /** Thrown when an exported receipt's booking fields change without a reason; the screen asks for one and saves again. */
    class ReasonRequired(val changes: List<Change>) : Exception("Für diese Änderung ist eine kurze Begründung nötig.")

    /** The stored receipt is another one than the save was worked out from ([ReceiptSave.seen]). Nothing was written; [saveExpense] compares again. */
    class ChangedMeanwhile : Exception()

    /** Thrown when an exported receipt may not be changed or deleted. */
    class Locked(message: String) : Exception(message)

    /**
     * The number now belongs to another record than the one the form had loaded: Kontor restored a backup while the Belege app stayed open.
     * When it was made tells them apart. Nothing is written or deleted.
     */
    private fun sameOne(stored: Long, loaded: Long, what: String) {
        if (stored != loaded) throw Locked("Hier steht inzwischen ein anderer $what, zum Beispiel nach dem Wiederherstellen einer Sicherung. Es wurde nichts geändert. Bitte gehen Sie zurück und öffnen Sie den $what neu.")
    }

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
     * [edit] (773): from a form; only what the user has changed is written. Changed here and elsewhere: [NeedsAnswer], nothing is written.
     * [reasonIsFor]: the changes the user saw when giving the reason.
     */
    suspend fun saveExpense(app: RechnungApp, e: Expense, attachment: Attachment?, reason: String? = null, lines: List<ExpenseLine>? = null,
                            edit: FormEntry? = null, reasonIsFor: List<Change>? = null): Long = withContext(Dispatchers.IO + StrictReads) {
        var plan = plan(app, e, attachment, reason, lines, edit)
        // The reason was given for these old and new values, not for others.
        if (reasonIsFor != null && plan.changes != reasonIsFor && plan.changes.isNotEmpty()) throw ReasonRequired(plan.changes)
        // From here on it ends even if the page is left, tidying up included. Outside of this block „left“ and „not saved“ look the
        // same: the photo of a receipt that is stored would be deleted.
        withContext(kotlinx.coroutines.NonCancellable) {
            // The photo comes first, so no receipt is ever stored without it. At worst a file is left that no receipt names.
            val stored = attachment?.takeIf { plan.newPhoto }?.let { store(app, "beleg_${if (e.id != 0L) "${e.id}" else "neu"}_${System.currentTimeMillis()}", it) }
            var name = stored
            val id = try {
                if (stored != null) name = BelegeHost.handOver(app, stored)
                var saved: Long? = null
                var tries = 0
                while (saved == null) {
                    try { saved = BelegeHost.saveReceipt(app, plan.save(app, name, reason), newFile = name.takeIf { stored != null }) } catch (c: ChangedMeanwhile) {
                        // Changed between reading and writing: compared again with what is stored now. It may be a question by then.
                        if (++tries == 3) throw Locked(KontorBelegeContract.NOT_SAVED)
                        val again = plan(app, e, attachment, reason, lines, edit)
                        if (again.changes.isNotEmpty() && again.changes != plan.changes) throw ReasonRequired(again.changes)
                        plan = again
                    }
                }
                saved
            } catch (e: Exception) {
                setOfNotNull(stored, name).forEach { file(app, it).delete() }
                throw e
            }
            // An exported receipt keeps its original file (the tax advisor has it); otherwise the old one goes.
            if (stored != null && !plan.locked) plan.before?.fileName?.takeIf { it != name }?.let { file(app, it).delete() }
            id
        }
    }

    /** What one save writes, worked out from the receipt as it was read ([before], [oldLines]). [lines] null = split unchanged. */
    private class Plan(val before: Expense?, val oldLines: List<ExpenseLine>, val row: Expense, val lines: List<ExpenseLine>?, val newPhoto: Boolean, val changes: List<Change>, val checkSeen: Boolean) {
        val locked = before?.exportedAt != null
        fun save(app: RechnungApp, name: String?, reason: String?): ReceiptSave {
            val now = System.currentTimeMillis()
            val device = if (changes.isEmpty()) "" else BelegeHost.deviceId(app)
            return ReceiptSave(
                // The export mark is never undone by a stale copy from the screen.
                if (before == null) row.copy(fileName = name ?: row.fileName)
                else row.copy(exportedAt = before.exportedAt, fileName = name ?: if (locked) before.fileName else row.fileName),
                lines,
                changes.map { c -> ExpenseCorrection(expenseId = row.id, field = c.field, oldValue = c.old,
                    newValue = if (c.field == "fileName") name ?: c.new else c.new, at = now, device = device, reason = reason!!.trim()) },
                before?.takeIf { checkSeen }?.let { SeenReceipt(it, oldLines) }
            )
        }
    }

    private suspend fun plan(app: RechnungApp, e: Expense, attachment: Attachment?, reason: String?, lines: List<ExpenseLine>?, edit: FormEntry?): Plan {
        // Asked here, too: an older Kontor would store it again. Without an answer the read itself fails (StrictReads).
        val before = if (e.id != 0L) app.database.expenseDao().getById(e.id) ?: throw Locked(BelegeDaoCalls.DELETED) else null
        if (before != null && edit != null) sameOne(before.createdAt, e.createdAt, "Beleg")
        val oldLines = if (before != null) app.database.expenseLineDao().forExpense(before.id) else emptyList()
        // Saved, but the answer got lost: the second try finds its own photo there. Nothing to ask, nothing to store again.
        val photo = attachment != null && !(edit != null && before?.fileName != null && before.fileName != edit.start.stored?.get("photo") && isStored(app, attachment, before.fileName))
        var wanted = ReceiptRecord(e, lines ?: oldLines, photo)
        if (before != null && edit != null) {
            val merged = ExpenseParts.all.merge(edit.start, wanted, ReceiptRecord(before, oldLines), edit.answers)
            if (merged.clashes.isNotEmpty()) throw NeedsAnswer(merged.clashes)
            wanted = merged.record
        }
        // 37: fewer than two lines = a plain receipt (Expense fields only).
        val newLines = if (lines == null) null else wanted.lines.takeIf { it.size >= 2 }
        if (newLines != null) require(sameCents(newLines.sumOf { it.gross }, wanted.expense.gross)) { "Die Teilbeträge ergeben nicht den Gesamtbetrag." }
        val locked = before?.exportedAt != null
        val linesChanged = lines != null && splitText(oldLines) != splitText(newLines.orEmpty())
        val changes = if (!locked) emptyList() else bookingChanges(before!!, wanted.expense) +
            listOfNotNull(if (wanted.newPhoto) Change("fileName", "Foto/Datei", before.fileName ?: "keine", "neue Datei") else null) +
            listOfNotNull(if (linesChanged) Change("lines", "Aufteilung", splitText(oldLines).ifBlank { "keine" }, splitText(newLines.orEmpty()).ifBlank { "keine" }) else null)
        if (changes.isNotEmpty() && reason.isNullOrBlank()) throw ReasonRequired(changes)
        return Plan(before, oldLines, wanted.expense, if (lines != null && (!locked || linesChanged)) newLines.orEmpty() else null, wanted.newPhoto, changes, edit != null)
    }

    /** Deletes a receipt and its file. [made]: when the receipt the user saw was made. An exported receipt can't be deleted ([Locked]) – except practice data ([force]). */
    suspend fun deleteExpense(app: RechnungApp, id: Long, force: Boolean = false, made: Long? = null) = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.expenseDao()
        val e = dao.getById(id) ?: return@withContext
        if (made != null) sameOne(e.createdAt, made, "Beleg")
        if (e.exportedAt != null && !force) throw Locked("Dieser Beleg wurde schon an den Steuerberater gegeben und kann nicht gelöscht werden. Ändern Sie ihn stattdessen – die Änderung wird mit Begründung festgehalten.")
        e.fileName?.let { file(app, it).delete() }
        if (force) dao.corrections(id).mapNotNull { c -> c.oldValue.takeIf { c.field == "fileName" } }.forEach { file(app, it).delete() }
        dao.deleteCorrections(id)
        app.database.expenseLineDao().deleteFor(id)
        dao.delete(id)
    }

    suspend fun saveStatement(app: RechnungApp, s: BankStatement, attachment: Attachment?): Long = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankStatementDao()
        if (s.id != 0L) dao.getById(s.id)?.let { sameOne(it.addedAt, s.addedAt, "Kontoauszug") }
        var row = s
        if (attachment != null) {
            val name = store(app, "kontoauszug_%04d-%02d_${System.currentTimeMillis()}".format(s.year, s.month), attachment)
            if (s.fileName.isNotBlank() && s.fileName != name) file(app, s.fileName).delete()
            row = s.copy(fileName = name)
        }
        require(row.fileName.isNotBlank()) { "Bitte eine Datei wählen." }
        dao.upsert(row).let { if (row.id != 0L) row.id else it }
    }

    suspend fun deleteStatement(app: RechnungApp, id: Long, made: Long? = null) = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankStatementDao()
        val s = dao.getById(id)
        if (s != null && made != null) sameOne(s.addedAt, made, "Kontoauszug")
        s?.fileName?.let { file(app, it).delete() }
        dao.delete(id)
    }

    // ------------------------------------------------------------ pure helpers (unit-tested)

    private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP)
    private fun num(v: BigDecimal) = money(v).toPlainString().replace('.', ',')

    internal fun sameCents(a: Double, b: Double) = Math.round(a * 100) == Math.round(b * 100)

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
