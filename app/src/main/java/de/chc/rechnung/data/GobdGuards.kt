package de.chc.rechnung.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 727 (external code review H5, Claas "Go" 10.12.2026): "an issued invoice is never changed" is enforced by the
 * **database itself**, not only by [de.chc.rechnung.domain.InvoiceRepository]. SQLite triggers abort every write that
 * would change an issued document, whatever code path (Room, raw SQL, a restored database) attempts it:
 *
 *  - `invoices`: once the status is not DRAFT (and the invoice is not an imported old invoice), every printed or
 *    legally relevant column is frozen. Allowed: FINALIZED → CANCELLED (Storno), the internal note and its change
 *    stamps, the archived-copy hashes from NULL to a value (once), and fields that never print
 *    (`deliveryPostalConfirmed`). Deleting an issued invoice is rejected.
 *  - `invoice_line_items`: no insert, update or delete on an issued invoice. The only update let through is
 *    `sourceProductId` → NULL (the foreign key's ON DELETE SET NULL when a product is deleted).
 *  - `payments`: never deleted and never changed on the app's own invoices (review H2) – a mistake is reversed by a
 *    negative counter-entry ([Payment.reversesPaymentId]).
 *
 * Imported old invoices (`isImported = 1`) are records of paper invoices, not documents this app issued; they keep
 * their existing rules (delete with retention warning, attachment can be added).
 *
 * The only deliberate bypass is "Übungsdaten löschen" before the first real invoice ([withoutGuards]).
 *
 * Also on every open: triggers in the main schema that are not ours are dropped (review M1) – a database file from a
 * tampered backup cannot bring its own triggers. Room's own invalidation triggers live in the TEMP schema and are
 * not affected.
 */
object GobdGuards {

    const val MESSAGE = "GoBD: Ein abgeschlossenes Dokument kann nicht geändert oder gelöscht werden."

    /** Columns of an issued invoice that can never change. */
    val FROZEN_INVOICE_COLUMNS = listOf(
        "invoiceNumber", "customerId", "templateId", "invoiceDate", "performanceDate", "paymentTermsDays",
        "kleinunternehmerAtIssue", "discountPercent", "taxRelevant", "deliveryAddressEnabled", "deliveryName",
        "deliveryStreet", "deliveryHouseNumber", "deliveryPostalCode", "deliveryCity", "notes", "isImported",
        "importedGrossTotal", "paymentType", "installmentCount", "installmentInterval", "paymentTerms", "firstDueDate",
        "invoiceYear", "invoiceSeq", "numberSeries", "customerNumber", "cancelsInvoiceId", "customerSnapshotJson",
        "issuerSnapshotJson", "attributeSnapshotJson", "performanceEndDate", "introText", "invoiceKind", "partialNo", "advanceGroupId", "advanceLabel", "deductionsCombined", "fixedDueDate"
    )

    private val LINE_COLUMNS = listOf("invoiceId", "position", "description", "quantity", "unit", "unitPriceNet", "taxRateType", "attributeValuesJson", "deductsInvoiceId", "grossPricing")

    private const val ABORT = "SELECT RAISE(ABORT, '$MESSAGE');"
    private const val PARENT_ISSUED = "(SELECT 1 FROM invoices i WHERE i.id = %s AND i.status <> 'DRAFT' AND i.isImported = 0)"

    val TRIGGER_NAMES = listOf("gobd_invoice_update", "gobd_invoice_delete", "gobd_line_insert", "gobd_line_update",
        "gobd_line_delete", "gobd_payment_update", "gobd_payment_delete")

    fun create(db: SupportSQLiteDatabase) {
        val frozen = FROZEN_INVOICE_COLUMNS.joinToString(" OR ") { "NEW.`$it` IS NOT OLD.`$it`" }
        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS gobd_invoice_update BEFORE UPDATE ON invoices " +
                "WHEN OLD.status <> 'DRAFT' AND OLD.isImported = 0 AND (" +
                "(NEW.status IS NOT OLD.status AND NOT (OLD.status = 'FINALIZED' AND NEW.status = 'CANCELLED')) OR $frozen " +
                "OR (OLD.issuedPdfSha256 IS NOT NULL AND (NEW.issuedPdfSha256 IS NOT OLD.issuedPdfSha256 " +
                "OR NEW.issuedXmlSha256 IS NOT OLD.issuedXmlSha256 OR NEW.issuedEInvoice IS NOT OLD.issuedEInvoice))" +
                ") BEGIN $ABORT END"
        )
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_invoice_delete BEFORE DELETE ON invoices WHEN OLD.status <> 'DRAFT' AND OLD.isImported = 0 BEGIN $ABORT END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_line_insert BEFORE INSERT ON invoice_line_items WHEN EXISTS ${PARENT_ISSUED.format("NEW.invoiceId")} BEGIN $ABORT END")
        val lineChanged = LINE_COLUMNS.joinToString(" OR ") { "NEW.`$it` IS NOT OLD.`$it`" } +
            " OR (NEW.sourceProductId IS NOT OLD.sourceProductId AND NEW.sourceProductId IS NOT NULL)"
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_line_update BEFORE UPDATE ON invoice_line_items WHEN EXISTS ${PARENT_ISSUED.format("OLD.invoiceId")} AND ($lineChanged) BEGIN $ABORT END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_line_delete BEFORE DELETE ON invoice_line_items WHEN EXISTS ${PARENT_ISSUED.format("OLD.invoiceId")} BEGIN $ABORT END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_payment_update BEFORE UPDATE ON payments WHEN EXISTS ${PARENT_ISSUED.format("OLD.invoiceId")} BEGIN $ABORT END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS gobd_payment_delete BEFORE DELETE ON payments WHEN EXISTS ${PARENT_ISSUED.format("OLD.invoiceId")} BEGIN $ABORT END")
    }

    fun drop(db: SupportSQLiteDatabase) {
        TRIGGER_NAMES.forEach { db.execSQL("DROP TRIGGER IF EXISTS $it") }
    }

    /** Review M1: drops every trigger in the main schema that neither the change stamps nor these guards created. */
    fun dropForeignTriggers(db: SupportSQLiteDatabase) {
        val foreign = mutableListOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type = 'trigger'").use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)
                if (!name.startsWith("stamp_") && name !in TRIGGER_NAMES) foreign += name
            }
        }
        foreign.forEach { db.execSQL("DROP TRIGGER IF EXISTS `${it.replace("`", "``")}`") }
    }

    /**
     * Runs [block] with the guards removed and puts them back afterwards, also on failure. Only for
     * [de.chc.rechnung.domain.PracticeData.delete] (practice data before the first real invoice). Call inside a transaction.
     */
    inline fun <T> withoutGuards(db: SupportSQLiteDatabase, block: () -> T): T {
        drop(db)
        try {
            return block()
        } finally {
            create(db)
        }
    }
}

/** 727 (schema 28): archived copy of issued invoices (H1) and payment reversals (H2). Guards: see [GobdGuards]. */
val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `issuedPdfSha256` TEXT")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `issuedXmlSha256` TEXT")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `issuedEInvoice` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `payments` ADD COLUMN `reversesPaymentId` INTEGER")
    }
}

/** 730 (M12): recurring invoices; Leistungszeitraum and origin on invoices. */
val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `performanceEndDate` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `recurringId` INTEGER")
        RECURRING_SQL.forEach { db.execSQL(it) }
    }
}

/** 731: intro text per invoice (D4) and per recurring invoice. */
val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `introText` TEXT")
        db.execSQL("ALTER TABLE `recurring_invoices` ADD COLUMN `introText` TEXT")
    }
}

/** 732: Abschlags- und Schlussrechnungen. */
val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `invoiceKind` TEXT NOT NULL DEFAULT 'NORMAL'")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `partialNo` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `advanceGroupId` INTEGER")
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `advanceLabel` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `invoice_line_items` ADD COLUMN `deductsInvoiceId` INTEGER")
    }
}

/** 733: one line per partial invoice or one combined line in a final invoice. */
val MIGRATION_31_32 = object : Migration(31, 32) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `deductionsCombined` INTEGER NOT NULL DEFAULT 0")
    }
}

/** 734: due-day rule on recurring plans (C13), gross pricing (D6), fixed due date, customer's federal state. */
val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `invoices` ADD COLUMN `fixedDueDate` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `invoice_line_items` ADD COLUMN `grossPricing` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `recurring_invoice_lines` ADD COLUMN `grossPricing` INTEGER NOT NULL DEFAULT 0")
        // Existing plans keep their payment term; new plans default to the 1st of the month (DueRule default).
        db.execSQL("ALTER TABLE `recurring_invoices` ADD COLUMN `dueRule` TEXT NOT NULL DEFAULT 'PAYMENT_TERM'")
        db.execSQL("ALTER TABLE `recurring_invoices` ADD COLUMN `dueDay` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `recurring_invoices` ADD COLUMN `dueWeekday` INTEGER NOT NULL DEFAULT 4")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `federalState` TEXT")
        // The change-stamp triggers list their columns; dropped here, recreated with federalState on open.
        db.execSQL("DROP TRIGGER IF EXISTS stamp_customers_update")
        db.execSQL("DROP TRIGGER IF EXISTS stamp_customers_keep")
    }
}

internal val RECURRING_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `recurring_invoices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `customerId` INTEGER NOT NULL, `templateId` INTEGER NOT NULL, `interval` TEXT NOT NULL, `monthsMask` INTEGER NOT NULL DEFAULT 4095, `nextPeriodStart` INTEGER NOT NULL, `endDate` INTEGER, `active` INTEGER NOT NULL DEFAULT 1, `paymentTermsDays` INTEGER NOT NULL DEFAULT 14, `paymentType` TEXT NOT NULL DEFAULT 'TRANSFER', `discountPercent` INTEGER NOT NULL DEFAULT 0, `taxRelevant` INTEGER NOT NULL DEFAULT 1, `deliveryAddressEnabled` INTEGER NOT NULL DEFAULT 0, `deliveryName` TEXT NOT NULL DEFAULT '', `deliveryStreet` TEXT NOT NULL DEFAULT '', `deliveryHouseNumber` TEXT NOT NULL DEFAULT '', `deliveryPostalCode` TEXT NOT NULL DEFAULT '', `deliveryCity` TEXT NOT NULL DEFAULT '', `notes` TEXT NOT NULL DEFAULT '', `createdFromInvoiceId` INTEGER, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE INDEX IF NOT EXISTS `index_recurring_invoices_customerId` ON `recurring_invoices` (`customerId`)",
    "CREATE TABLE IF NOT EXISTS `recurring_invoice_lines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recurringId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `description` TEXT NOT NULL, `quantity` REAL NOT NULL, `unit` TEXT NOT NULL, `unitPriceNet` REAL NOT NULL, `taxRateType` TEXT NOT NULL, `attributeValuesJson` TEXT NOT NULL DEFAULT '{}', `sourceProductId` INTEGER, FOREIGN KEY(`recurringId`) REFERENCES `recurring_invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`sourceProductId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "CREATE INDEX IF NOT EXISTS `index_recurring_invoice_lines_recurringId` ON `recurring_invoice_lines` (`recurringId`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_invoice_lines_sourceProductId` ON `recurring_invoice_lines` (`sourceProductId`)"
)
