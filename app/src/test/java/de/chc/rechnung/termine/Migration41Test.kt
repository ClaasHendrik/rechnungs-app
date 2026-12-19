package de.chc.rechnung.termine

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Schema 41: the Termine tables are added; Room validates them against 41.json and existing rows stay. */
@RunWith(AndroidJUnit4::class)
class Migration41Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrates40to41() {
        helper.createDatabase("m41.db", 40).use {
            it.execSQL("INSERT INTO handback_batches (batchId, module, resultJson, createdAt) VALUES ('TEST-1', 'belege', '{}', 1)")
        }
        helper.runMigrationsAndValidate("m41.db", 41, true, MIGRATION_40_41).use { db ->
            db.query("SELECT COUNT(*) FROM handback_batches").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM appointments").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
