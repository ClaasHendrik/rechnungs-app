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
        DeviceInfo::class, de.chc.rechnung.belege.ExpenseCorrection::class,
        RecurringInvoice::class, RecurringInvoiceLine::class,
        de.chc.rechnung.zeiten.Project::class, de.chc.rechnung.zeiten.TimeEntry::class,
        de.chc.rechnung.pakete.PaketInstallation::class,
        // --- S (Belege & Ausgaben), schema 37: split receipts + imported bank lines ---
        de.chc.rechnung.belege.ExpenseLine::class, de.chc.rechnung.belege.BankLine::class,
        de.chc.rechnung.belege.BankCsvMapping::class,
        // --- end S ---
        // --- Z (Einkauf), schema 39 ---
        de.chc.rechnung.einkauf.SupplierDetails::class, de.chc.rechnung.einkauf.ProductSource::class,
        de.chc.rechnung.einkauf.PurchaseOrder::class, de.chc.rechnung.einkauf.PurchaseOrderLine::class,
        de.chc.rechnung.einkauf.ReceivedInvoiceSplit::class,
        de.chc.rechnung.einkauf.StockItem::class, de.chc.rechnung.einkauf.StockMovement::class,
        de.chc.rechnung.verbund.HandbackBatch::class,
        de.chc.rechnung.termine.Appointment::class, de.chc.rechnung.termine.AppointmentWorker::class,
        de.chc.rechnung.termine.AppointmentSkip::class,
        de.chc.rechnung.termine.AppointmentDone::class,
        CustomerAddress::class,
        CustomerAddressLog::class,
        RequestKey::class, BankLineLink::class
    ],
    version = 45,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun customerDao(): CustomerDao
    abstract fun requestKeyDao(): RequestKeyDao
    abstract fun outgoingDao(): de.chc.rechnung.ausgang.OutgoingDao
    abstract fun productDao(): ProductDao
    abstract fun invoiceTemplateDao(): InvoiceTemplateDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun invoiceLineItemDao(): InvoiceLineItemDao
    abstract fun attributeCategoryDao(): AttributeCategoryDao
    abstract fun attributeOptionDao(): AttributeOptionDao
    abstract fun paymentDao(): PaymentDao
    abstract fun reminderDao(): ReminderDao
    abstract fun orderDao(): OrderDao
    abstract fun verbundPageDao(): VerbundPageDao
    abstract fun orderLineItemDao(): OrderLineItemDao
    abstract fun offerDao(): OfferDao
    abstract fun offerLineItemDao(): OfferLineItemDao
    abstract fun unitDao(): UnitDao
    abstract fun priceMatrixGroupDao(): PriceMatrixGroupDao
    abstract fun receivedInvoiceDao(): ReceivedInvoiceDao
    abstract fun expenseDao(): de.chc.rechnung.belege.ExpenseDao
    abstract fun bankStatementDao(): de.chc.rechnung.belege.BankStatementDao
    abstract fun recurringInvoiceDao(): RecurringInvoiceDao
    abstract fun projectDao(): de.chc.rechnung.zeiten.ProjectDao
    abstract fun timeEntryDao(): de.chc.rechnung.zeiten.TimeEntryDao
    abstract fun zeitenPageDao(): de.chc.rechnung.zeiten.ZeitenPageDao
    abstract fun paketInstallationDao(): de.chc.rechnung.pakete.PaketInstallationDao
    // --- S (Belege & Ausgaben), schema 37 ---
    abstract fun expenseLineDao(): de.chc.rechnung.belege.ExpenseLineDao
    abstract fun bankLineDao(): de.chc.rechnung.belege.BankLineDao
    abstract fun belegePageDao(): de.chc.rechnung.belege.BelegePageDao
    abstract fun bankCsvMappingDao(): de.chc.rechnung.belege.BankCsvMappingDao
    abstract fun einkaufDao(): de.chc.rechnung.einkauf.EinkaufDao
    abstract fun lagerDao(): de.chc.rechnung.einkauf.LagerDao
    abstract fun handbackDao(): de.chc.rechnung.verbund.HandbackDao
    abstract fun appointmentDao(): de.chc.rechnung.termine.AppointmentDao
    abstract fun customerAddressDao(): CustomerAddressDao
    // --- end S ---

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: builder(context, "rechnungen.db")
                    .addCallback(ChangeStamps.callback(context.applicationContext))
                    .build().also { instance = it }
            }

        private fun builder(context: Context, name: String) =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                    // Real migration (see Migrations.kt) so existing customers,
                    // products and invoices survive this schema update instead
                    // of being wiped. 727 (review L1): no destructive fallback on a
                    // downgrade any more - installing an older build over a newer
                    // database now stops with an error instead of wiping the books.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, de.chc.rechnung.zeiten.MIGRATION_33_34, de.chc.rechnung.zeiten.MIGRATION_34_35, de.chc.rechnung.pakete.MIGRATION_35_36, de.chc.rechnung.belege.MIGRATION_36_37 /* S */, MIGRATION_37_38 /* Z, Einkauf A */, de.chc.rechnung.einkauf.MIGRATION_38_39 /* Z, Einkauf tables */, de.chc.rechnung.verbund.MIGRATION_39_40 /* Z, hand-back */, de.chc.rechnung.termine.MIGRATION_40_41 /* Z for S, Termine */, de.chc.rechnung.termine.MIGRATION_41_42 /* Z for S, per-date done */, MIGRATION_42_43 /* Z for S, addresses + IBAN */, MIGRATION_43_44, MIGRATION_44_45)

        /**
         * 770: opens another database file once, with every migration and Room's own check of the result, and closes it again.
         * Throws when the app could not work with it. The file is changed: only for throwaway copies (restore).
         */
        fun tryOpen(context: Context, name: String) {
            val db = builder(context, name).build()
            try { db.openHelper.writableDatabase.version } finally { db.close() }
        }

        /** Closes the database and forgets the instance (restore replaces the file underneath). */
        fun closeAndReset() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
