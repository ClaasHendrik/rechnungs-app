package de.chc.belege

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import de.chc.rechnung.belege.BankCsvMapping
import de.chc.rechnung.belege.BankCsvMappingDao
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineDao
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.BankStatementDao
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.ExpenseDao
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.belege.ExpenseLineDao
import de.chc.rechnung.data.TaxRateType
import java.time.LocalDate

/**
 * The Belege app's own database: only the module's tables (BelegeBackupPart.TABLES), with the same entities and the
 * same column types as in Kontor, so the hand-over (design §8) can copy rows 1:1 with stable ids. Version 1 of this
 * app's own schema; it does not follow Kontor's numbering.
 */
@Database(
    entities = [Expense::class, ExpenseCorrection::class, ExpenseLine::class, BankStatement::class, BankLine::class, BankCsvMapping::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(BelegeConverters::class)
abstract class BelegeDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun bankStatementDao(): BankStatementDao
    abstract fun expenseLineDao(): ExpenseLineDao
    abstract fun bankLineDao(): BankLineDao
    abstract fun belegePageDao(): de.chc.rechnung.belege.BelegePageDao
    abstract fun bankCsvMappingDao(): BankCsvMappingDao

    companion object {
        const val NAME = "belege.db"
        fun create(context: Context): BelegeDatabase =
            Room.databaseBuilder(context, BelegeDatabase::class.java, NAME).addCallback(stamps(context.applicationContext)).build()

        /** Same receipt change stamps as in Kontor (level B): device table + the expenses triggers from ChangeStamps. */
        private fun stamps(context: Context) = object : RoomDatabase.Callback() {
            override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                de.chc.rechnung.data.ChangeStamps.createDeviceTable(db, context)
                de.chc.rechnung.data.ChangeStamps.receiptTriggers(db)
            }
        }
    }
}

/** Same storage as Kontor's Converters for the types Belege uses (epoch day, enum name). */
class BelegeConverters {
    @TypeConverter fun fromEpochDay(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }
    @TypeConverter fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun fromTaxRateType(value: TaxRateType): String = value.name
    @TypeConverter fun toTaxRateType(value: String): TaxRateType = TaxRateType.valueOf(value)
}
