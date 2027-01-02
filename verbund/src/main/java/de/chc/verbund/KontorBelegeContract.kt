package de.chc.verbund

/**
 * Belege app ↔ Kontor (Z, 19.12.2026; Claas: all app data lives in Kontor's database, M #55). The Belege app keeps its
 * screens and DAO interfaces and replaces its own Room database with remote DAOs that call [DAO]. Kontor runs the same
 * DAO call on its own tables, so both apps share one set of receipts, statements and bank lines.
 *
 * Wire format: arg = request JSON {"op": "<dao>.<method>", …args}; answer Bundle [KEY_JSON] = {"ok": value} or
 * {"error": German message}. Rows use de.chc.rechnung.belege.BelegeJson (shared source of both apps).
 * Files (photos/PDFs of receipts and statements) never travel as paths: [ADD_FILE] / [FILE] with a file descriptor.
 * Changes are announced on VerbundChanges.changedUri(kontor, "belege").
 */
object KontorBelegeContract {
    const val KEY_JSON = "json"
    const val KEY_FILE = "file"

    /** One DAO call, see the op list below. */
    const val DAO = "belege.dao"
    /** arg = file name, extras [KEY_FILE] = read-only file descriptor → {"ok": stored file name} (may differ if the name was taken). */
    const val ADD_FILE = "belege.addFile"
    /** arg = file name → Bundle with [KEY_FILE] = read-only file descriptor, or {"error": …}. */
    const val FILE = "belege.file"
    /**
     * „Daten an Kontor zurückgeben“: arg = {"batchId", "expenses", "corrections", "lines", "statements", "bankLines",
     * "mappings"} with the app's own ids (files sent before with [ADD_FILE], names as it answered). Kontor imports
     * everything in one transaction, once per batchId, and answers {"ok": {"expenses": n, "gross": "123.45",
     * "corrections": n, "lines": n, "statements": n, "bankLines": n, "bankLinesSkipped": n, "mappings": n}}.
     */
    const val HANDBACK = "belege.handback"

    // ---- ops for [DAO] ----
    const val EXPENSES_ALL = "expense.getAll"            // → [Expense]
    const val EXPENSES_BETWEEN = "expense.getBetween"    // from, to (ISO) → [Expense]
    const val EXPENSE_BY_ID = "expense.getById"          // id → Expense | null
    const val EXPENSE_UPSERT = "expense.upsert"          // row → id
    /**
     * One whole save, stored completely or not at all: row, lines (null = split unchanged, [] = none), corrections (of an
     * exported receipt; without them a changed booking field is refused), photo (fingerprint of a new file, so that a repeat
     * with another photo is another save) → id. The file goes first with [ADD_FILE]. An older Kontor answers [UNKNOWN_CALL].
     */
    const val EXPENSE_SAVE = "expense.save"
    /**
     * 773, with [EXPENSE_SAVE]: the receipt as the app has just read it {row, lines}. If Kontor holds another version by then, nothing is
     * stored and the answer carries [CHANGED]; the app reads and compares again. An older Kontor ignores it.
     */
    const val SEEN = "seen"
    const val CHANGED = "changed"
    const val NOT_SAVED = "Das hat gerade nicht geklappt. Bitte versuchen Sie es noch einmal."
    const val EXPENSE_DELETE = "expense.delete"          // id
    const val EXPENSE_MARK_EXPORTED = "expense.markExported" // ids, at
    const val CORRECTIONS = "expense.corrections"        // expenseId → [ExpenseCorrection]
    const val CORRECTIONS_ALL = "expense.allCorrections" // → [ExpenseCorrection]
    const val CORRECTION_INSERT = "expense.insertCorrection" // row → id
    const val CORRECTIONS_DELETE = "expense.deleteCorrections" // expenseId
    const val STATEMENTS_ALL = "statement.getAll"
    const val STATEMENT_BY_ID = "statement.getById"
    const val STATEMENT_UPSERT = "statement.upsert"
    const val STATEMENT_DELETE = "statement.delete"
    const val LINES_FOR = "line.forExpense"              // expenseId
    const val LINES_FOR_MANY = "line.forExpenses"        // ids
    const val LINES_INSERT = "line.insertAll"            // rows
    const val LINES_DELETE = "line.deleteFor"            // expenseId
    const val BANK_ALL = "bankLine.getAll"
    const val BANK_OPEN = "bankLine.open"
    const val BANK_OPEN_INCOMING = "bankLine.openIncoming"
    const val BANK_BY_ID = "bankLine.getById"
    const val BANK_ADDED = "bankLine.added"              // rows added by hand; since 771
    const val BANK_DELETE_ADDED = "bankLine.deleteAdded" // id → number of removed rows; since 771
    /** What Kontor answers to a call it does not know, because it is older than the asking app. Must not change. */
    const val UNKNOWN_CALL = "Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor."
    const val BANK_INSERT = "bankLine.insert"            // row → id or -1 (same dedupeKey)
    const val BANK_SET_STATUS = "bankLine.setStatus"     // id, status, invoiceId
    const val MAPPING_GET = "mapping.get"                // signature → string | null
    const val MAPPING_PUT = "mapping.put"                // row

    const val NO_KONTOR = "Kontor ist nicht erreichbar. Bitte installieren oder aktualisieren Sie Kontor."
}
