package de.chc.rechnung.verbund

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import de.chc.rechnung.data.AppDatabase

/**
 * „Daten an Kontor zurückgeben“ (Claas 19.12.: all app data in Kontor's DB). A module app that still holds data in
 * its own database sends it in one call with a batch id. Kontor imports it in ONE transaction and remembers the
 * batch id with its result, so a retry after a lost answer returns the first result instead of importing twice.
 */
@Entity(tableName = "handback_batches")
data class HandbackBatch(
    @PrimaryKey val batchId: String,
    val module: String,
    val resultJson: String,
    val createdAt: Long
)

@Dao
interface HandbackDao {
    @Query("SELECT * FROM handback_batches WHERE batchId = :batchId")
    suspend fun get(batchId: String): HandbackBatch?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(b: HandbackBatch)
}

object Handback {
    /** 770: the answer a module app may empty its data on is only given when every row sent is really stored. */
    fun complete(stored: Int, sent: Int) = require(stored == sent) {
        "Kontor konnte nicht alles übernehmen. Es wurde nichts geändert, Ihre Daten bleiben in der Zusatz-App."
    }

    /**
     * Runs [import] once per [batchId]: inside one transaction, stores its result JSON and returns it. The same
     * batch id again returns the stored result without calling [import].
     */
    suspend fun once(db: AppDatabase, module: String, batchId: String, import: suspend () -> String): String {
        require(batchId.isNotBlank()) { "batchId fehlt" }
        db.handbackDao().get(batchId)?.let { return it.resultJson }
        return db.withTransaction {
            db.handbackDao().get(batchId)?.resultJson ?: import().also {
                db.handbackDao().insert(HandbackBatch(batchId, module, it, System.currentTimeMillis()))
            }
        }
    }
}

/** Schema 40 (Z, 19.12.): the hand-back batch table. */
val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `handback_batches` (`batchId` TEXT NOT NULL, `module` TEXT NOT NULL, `resultJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`batchId`))")
    }
}
