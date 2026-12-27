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
import de.chc.verbund.HandbackContent
import org.json.JSONObject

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

    /** 772: the same records were handed back before, with other values. The app that asks deletes nothing. */
    const val OTHER_VERSION = "Diese Daten sind schon von einem anderen Gerät in Kontor, hier wurde danach etwas geändert. Es ist nichts gelöscht. " +
        "Bitte vergleichen Sie beides und tragen Sie die Änderung in Kontor nach."

    /** What the app says about its data, see [HandbackContent]; empty from an app before 772. */
    class Sent(val batchId: String, val records: String = "", val fingerprint: String = "") {
        constructor(batchId: String, r: JSONObject) : this(batchId, r.optString(HandbackContent.RECORDS), r.optString(HandbackContent.FINGERPRINT))
    }

    /**
     * The answer given before to this batch or, from another phone, to the same records; null if there was none. Refuses when the
     * values were different then. An answer stored before 772 has no fingerprint: the app compares the sums, as before.
     */
    suspend fun known(db: AppDatabase, sent: Sent): String? {
        val before = db.handbackDao().get(sent.batchId) ?: sent.records.takeIf { it.isNotEmpty() }?.let { db.handbackDao().get(it) } ?: return null
        val then = JSONObject(before.resultJson).optString(HandbackContent.FINGERPRINT)
        require(then.isEmpty() || sent.fingerprint.isEmpty() || then == sent.fingerprint) { OTHER_VERSION }
        return before.resultJson
    }

    /** Remembers [result] for the batch and for its records, and returns it as stored. */
    suspend fun keep(db: AppDatabase, module: String, sent: Sent, result: String): String {
        val json = if (sent.fingerprint.isEmpty()) result else JSONObject(result).put(HandbackContent.FINGERPRINT, sent.fingerprint).toString()
        for (id in setOf(sent.batchId, sent.records)) if (id.isNotEmpty()) db.handbackDao().insert(HandbackBatch(id, module, json, System.currentTimeMillis()))
        return json
    }

    /**
     * Runs [import] once per batch: inside one transaction, stores its result JSON and returns it. The same batch again, or the
     * same records from another phone, returns the stored result without calling [import].
     */
    suspend fun once(db: AppDatabase, module: String, sent: Sent, import: suspend () -> String): String {
        require(sent.batchId.isNotBlank()) { "batchId fehlt" }
        known(db, sent)?.let { return it }
        return db.withTransaction { known(db, sent) ?: keep(db, module, sent, import()) }
    }

    suspend fun once(db: AppDatabase, module: String, batchId: String, import: suspend () -> String) = once(db, module, Sent(batchId), import)
}

/** Schema 40 (Z, 19.12.): the hand-back batch table. */
val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `handback_batches` (`batchId` TEXT NOT NULL, `module` TEXT NOT NULL, `resultJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`batchId`))")
    }
}
