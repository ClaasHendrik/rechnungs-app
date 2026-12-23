package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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

    /** Keys only matter for a repeated save; old ones go. */
    @Query("DELETE FROM request_keys WHERE createdAt < :before")
    suspend fun deleteBefore(before: Long)
}

/** 44: request keys; an offer knows its order; an outgoing bank line knows its receipt or supplier invoice. Additive only. */
val MIGRATION_43_44 = object : Migration(43, 44) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `request_keys` (`requestKey` TEXT NOT NULL, `kind` TEXT NOT NULL, `recordId` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`requestKey`))")
        db.execSQL("ALTER TABLE `offers` ADD COLUMN `orderId` INTEGER DEFAULT NULL REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offers_orderId` ON `offers` (`orderId`)")
        db.execSQL("ALTER TABLE `bank_lines` ADD COLUMN `expenseId` INTEGER DEFAULT NULL REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("ALTER TABLE `bank_lines` ADD COLUMN `receivedInvoiceId` INTEGER DEFAULT NULL REFERENCES `received_invoices`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_lines_expenseId` ON `bank_lines` (`expenseId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_lines_receivedInvoiceId` ON `bank_lines` (`receivedInvoiceId`)")
    }
}
