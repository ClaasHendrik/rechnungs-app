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
 * The Zeiten app's old own database (zeiten.db, version 1). Since M #41 (Claas 19.12.: all data in Kontor's database)
 * it is only read for „Daten an Kontor zurückgeben“ (and for Kontor's last mirror refresh of an earlier take-over),
 * then emptied. New data never goes here.
 */
@Database(entities = [Project::class, TimeEntry::class], version = 1, exportSchema = false)
@TypeConverters(ZeitenConverters::class)
abstract class ZeitenLocalDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun timeEntryDao(): TimeEntryDao
    abstract fun zeitenPageDao(): de.chc.rechnung.zeiten.ZeitenPageDao

    companion object {
        const val NAME = "zeiten.db"
        fun create(context: Context): ZeitenLocalDatabase = Room.databaseBuilder(context, ZeitenLocalDatabase::class.java, NAME).build()
    }
}

class ZeitenConverters {
    // Same storage as Kontor's Converters (epoch day), so rows copy 1:1.
    @TypeConverter fun fromEpochDay(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }
    @TypeConverter fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
}
