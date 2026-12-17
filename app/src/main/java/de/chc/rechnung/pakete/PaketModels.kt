package de.chc.rechnung.pakete

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Stream B, schema 36: one row each time a package is applied – which package, which version and Rechtsstand, the
 * answers given and what was added. The newest row is the business's current industry; older rows stay as history
 * (C21: changing the industry later is allowed). Lives in the database, so backups and „Kontor am PC“ carry it.
 */
@Entity(tableName = "package_installs")
data class PaketInstallation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageId: String,
    val packageVersion: String,
    /** Rechtsstand of the package at the time; "" = not checked by experts yet. */
    val rechtsstand: String,
    /** Answers as "questionId=optionId" lines (see [PaketInstaller.encodeAnswers]). */
    val answers: String,
    /** Human-readable summary of what was added or changed, German. */
    val summary: String,
    val appliedAt: Long
)

@Dao
interface PaketInstallationDao {
    @Insert suspend fun insert(row: PaketInstallation): Long
    @Query("SELECT * FROM package_installs ORDER BY appliedAt DESC, id DESC") suspend fun getAll(): List<PaketInstallation>
    @Query("SELECT * FROM package_installs ORDER BY appliedAt DESC, id DESC LIMIT 1") fun observeCurrent(): Flow<PaketInstallation?>
    @Query("SELECT * FROM package_installs ORDER BY appliedAt DESC, id DESC LIMIT 1") suspend fun current(): PaketInstallation?
}

/** 742 (stream B): table `package_installs`. New table only, no existing data touched. */
val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(PAKETE_SQL)
    }
}

internal const val PAKETE_SQL =
    "CREATE TABLE IF NOT EXISTS `package_installs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageId` TEXT NOT NULL, `packageVersion` TEXT NOT NULL, `rechtsstand` TEXT NOT NULL, `answers` TEXT NOT NULL, `summary` TEXT NOT NULL, `appliedAt` INTEGER NOT NULL)"
