package de.chc.rechnung.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.Expense

/**
 * Schema 44: a save from an extra app carries a key of its own. When the answer got lost and the same save comes again,
 * the key is known and the record already stored is returned instead of a second one (770, suite map gap 4).
 */
@Entity(tableName = "request_keys")
data class RequestKey(
    @PrimaryKey val requestKey: String,
    /** What was stored, e.g. "timeEntry". */
    val kind: String,
    val recordId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface RequestKeyDao {
    @Query("SELECT * FROM request_keys WHERE requestKey = :key")
    suspend fun get(key: String): RequestKey?

    @Insert
    suspend fun insert(key: RequestKey)

    /** For a form's key: it always names the record the form belongs to now. */
    @androidx.room.Upsert
    suspend fun put(key: RequestKey)

    /** Keys only matter for a repeated save; old ones go. */
    @Query("DELETE FROM request_keys WHERE createdAt < :before")
    suspend fun deleteBefore(before: Long)
}

/**
 * Schema 44: an outgoing payment and what it paid – a receipt or a supplier invoice, with the share of the amount. A table
 * and not a column, because one payment can cover several receipts (collective transfer, credit card bill; M2's design).
 * Lives in Kontor only. A deleted bank line, receipt or invoice takes its links along.
 */
@Entity(
    tableName = "bank_line_links",
    foreignKeys = [
        ForeignKey(entity = BankLine::class, parentColumns = ["id"], childColumns = ["bankLineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Expense::class, parentColumns = ["id"], childColumns = ["expenseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ReceivedInvoice::class, parentColumns = ["id"], childColumns = ["receivedInvoiceId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [
        Index(value = ["bankLineId", "expenseId"], unique = true),
        Index(value = ["bankLineId", "receivedInvoiceId"], unique = true),
        Index("expenseId"), Index("receivedInvoiceId")
    ]
)
data class BankLineLink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankLineId: Long,
    val expenseId: Long? = null,
    val receivedInvoiceId: Long? = null,
    /** Share of the payment for this document, in euros, positive. */
    val amount: Double,
    /** This link marked the supplier invoice as paid, so undoing it may take the mark back (a mark set by hand stays). */
    @ColumnInfo(defaultValue = "0") val setPaid: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** 44: request keys; an offer knows its order; outgoing payments are linked to receipts and supplier invoices. Additive only. */
val MIGRATION_43_44 = object : Migration(43, 44) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `request_keys` (`requestKey` TEXT NOT NULL, `kind` TEXT NOT NULL, `recordId` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`requestKey`))")
        db.execSQL("ALTER TABLE `offers` ADD COLUMN `orderId` INTEGER DEFAULT NULL REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offers_orderId` ON `offers` (`orderId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `bank_line_links` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bankLineId` INTEGER NOT NULL, `expenseId` INTEGER, `receivedInvoiceId` INTEGER, `amount` REAL NOT NULL, `setPaid` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, " +
            "FOREIGN KEY(`bankLineId`) REFERENCES `bank_lines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`receivedInvoiceId`) REFERENCES `received_invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bank_line_links_bankLineId_expenseId` ON `bank_line_links` (`bankLineId`, `expenseId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bank_line_links_bankLineId_receivedInvoiceId` ON `bank_line_links` (`bankLineId`, `receivedInvoiceId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_line_links_expenseId` ON `bank_line_links` (`expenseId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_line_links_receivedInvoiceId` ON `bank_line_links` (`receivedInvoiceId`)")
    }
}
