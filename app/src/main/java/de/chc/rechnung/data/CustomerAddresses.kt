package de.chc.rechnung.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema 43 (Z for S, Claas 20.12.): extra addresses of a customer/supplier. The Rechnungsadresse stays in the
 * customer's own columns, so invoices, PDFs and e-invoices are unchanged; „Als Rechnungsadresse“ swaps the values.
 */
@Entity(
    tableName = "customer_addresses",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("customerId")],
)
data class CustomerAddress(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    /** e.g. „Lager Nord“. */
    @ColumnInfo(defaultValue = "''") val label: String = "",
    @ColumnInfo(defaultValue = "''") val street: String = "",
    @ColumnInfo(defaultValue = "''") val houseNumber: String = "",
    @ColumnInfo(defaultValue = "''") val postalCode: String = "",
    @ColumnInfo(defaultValue = "''") val city: String = "",
    @ColumnInfo(defaultValue = "'Deutschland'") val country: String = "Deutschland",
    @ColumnInfo(defaultValue = "1") val isDelivery: Boolean = true,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0,
)

/** Background log of address changes (Claas: "only in the background via a log file"); not shown in the UI. */
@Entity(
    tableName = "customer_address_log",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("customerId")],
)
data class CustomerAddressLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val changedAt: Long,
    /** One line each: „Straße 1, 12345 Ort, Land“. */
    val oldAddress: String,
    val newAddress: String,
    /** SCANNER · EDIT · SWAP (another address made the Rechnungsadresse). */
    @ColumnInfo(defaultValue = "''") val source: String = "",
)

@Dao
interface CustomerAddressDao {
    @Query("SELECT * FROM customer_addresses WHERE customerId = :customerId ORDER BY id")
    suspend fun addresses(customerId: Long): List<CustomerAddress>

    /** For matching. */
    @Query("SELECT * FROM customer_addresses ORDER BY customerId, id")
    suspend fun allAddresses(): List<CustomerAddress>

    @Upsert
    suspend fun upsertAddress(a: CustomerAddress): Long

    @Query("DELETE FROM customer_addresses WHERE id = :id")
    suspend fun deleteAddress(id: Long)

    @Insert
    suspend fun addLog(log: CustomerAddressLog): Long

    /** GDPR erasure request (CustomerPrivacy). */
    @Query("DELETE FROM customer_address_log WHERE customerId = :customerId")
    suspend fun deleteLog(customerId: Long)

    @Query("SELECT * FROM customer_address_log WHERE customerId = :customerId ORDER BY changedAt, id")
    suspend fun logOf(customerId: Long): List<CustomerAddressLog>
}

val MIGRATION_42_43 = object : Migration(42, 43) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `iban` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `mainIsDelivery` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE TABLE IF NOT EXISTS `customer_addresses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `customerId` INTEGER NOT NULL, `label` TEXT NOT NULL DEFAULT '', `street` TEXT NOT NULL DEFAULT '', `houseNumber` TEXT NOT NULL DEFAULT '', `postalCode` TEXT NOT NULL DEFAULT '', `city` TEXT NOT NULL DEFAULT '', `country` TEXT NOT NULL DEFAULT 'Deutschland', `isDelivery` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_addresses_customerId` ON `customer_addresses` (`customerId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `customer_address_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `customerId` INTEGER NOT NULL, `changedAt` INTEGER NOT NULL, `oldAddress` TEXT NOT NULL, `newAddress` TEXT NOT NULL, `source` TEXT NOT NULL DEFAULT '', FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_address_log_customerId` ON `customer_address_log` (`customerId`)")
        // The contact the user confirmed for an e-invoice (S): remembered instead of matching by name again.
        db.execSQL("ALTER TABLE `received_invoices` ADD COLUMN `supplierId` INTEGER DEFAULT NULL REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_received_invoices_supplierId` ON `received_invoices` (`supplierId`)")
        // The customer change stamps now also watch iban/mainIsDelivery: rebuild the two customer update triggers.
        db.execSQL("DROP TRIGGER IF EXISTS stamp_customers_update")
        db.execSQL("DROP TRIGGER IF EXISTS stamp_customers_keep")
        ChangeStamps.createTriggers(db)
    }
}
