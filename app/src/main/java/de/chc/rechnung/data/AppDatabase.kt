package de.chc.rechnung.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        Customer::class, Product::class, InvoiceTemplate::class, Invoice::class, InvoiceLineItem::class,
        AttributeCategory::class, AttributeOption::class, Payment::class, Order::class, OrderLineItem::class,
        Offer::class, OfferLineItem::class, UnitEntity::class, PriceMatrixGroup::class, Reminder::class,
        ReceivedInvoice::class, de.chc.rechnung.belege.Expense::class, de.chc.rechnung.belege.BankStatement::class,
        DeviceInfo::class, de.chc.rechnung.belege.ExpenseCorrection::class
    ],
    version = 27,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun customerDao(): CustomerDao
    abstract fun productDao(): ProductDao
    abstract fun invoiceTemplateDao(): InvoiceTemplateDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun invoiceLineItemDao(): InvoiceLineItemDao
    abstract fun attributeCategoryDao(): AttributeCategoryDao
    abstract fun attributeOptionDao(): AttributeOptionDao
    abstract fun paymentDao(): PaymentDao
    abstract fun reminderDao(): ReminderDao
    abstract fun orderDao(): OrderDao
    abstract fun orderLineItemDao(): OrderLineItemDao
    abstract fun offerDao(): OfferDao
    abstract fun offerLineItemDao(): OfferLineItemDao
    abstract fun unitDao(): UnitDao
    abstract fun priceMatrixGroupDao(): PriceMatrixGroupDao
    abstract fun receivedInvoiceDao(): ReceivedInvoiceDao
    abstract fun expenseDao(): de.chc.rechnung.belege.ExpenseDao
    abstract fun bankStatementDao(): de.chc.rechnung.belege.BankStatementDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rechnungen.db"
                )
                    // Real migration (see Migrations.kt) so existing customers,
                    // products and invoices survive this schema update instead
                    // of being wiped. Destructive fallback is kept only for a
                    // *downgrade* (installing an older build over a newer
                    // database), which has no meaningful migration path anyway.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27)
                    .addCallback(ChangeStamps.callback(context.applicationContext))
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build().also { instance = it }
            }

        /** Closes the database and forgets the instance (restore replaces the file underneath). */
        fun closeAndReset() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
