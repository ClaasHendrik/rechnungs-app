package de.chc.rechnung.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ProjectDao
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.TimeEntryDao
import java.time.LocalDate

/**
 * The Zeiten app's own database (zeiten.db): only the module's tables, same entities and columns as in Kontor, so
 * the hand-over can copy rows 1:1 with stable ids. Version 1 of this app's own schema.
 *
 * It keeps Kontor's class name because the shared Zeiten code says `app.database.customerDao()` etc.: those
 * accessors are plain functions here and read Kontor over the Verbund ([KontorData]); nothing of Kontor is stored.
 */
@Database(entities = [Project::class, TimeEntry::class], version = 1, exportSchema = false)
@TypeConverters(ZeitenConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun timeEntryDao(): TimeEntryDao

    lateinit var kontor: KontorData
    fun customerDao() = kontor.customers
    fun productDao() = kontor.products
    fun offerDao() = kontor.offers
    fun orderDao() = kontor.orders
    fun invoiceDao() = kontor.invoices
    fun invoiceTemplateDao() = kontor.templates

    companion object {
        const val NAME = "zeiten.db"
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).build().also { it.kontor = KontorData(context.applicationContext) }
    }
}

class ZeitenConverters {
    // Same storage as Kontor's Converters (epoch day), so rows copy 1:1.
    @TypeConverter fun fromEpochDay(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }
    @TypeConverter fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
}
