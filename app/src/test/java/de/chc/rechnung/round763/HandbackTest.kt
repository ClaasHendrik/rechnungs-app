package de.chc.rechnung.round763

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.verbund.Handback
import de.chc.rechnung.verbund.MIGRATION_39_40
import de.chc.verbund.VerbundChanges
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Schema 40: a hand-back batch imports once; the same batch id again returns the first result (lost answer → retry). */
@RunWith(AndroidJUnit4::class)
class HandbackTest {
    @Test fun sameBatchImportsOnce() = runBlocking {
        var runs = 0
        val first = Handback.once(app.database, "belege", "b-1") { runs++; """{"expenses":3}""" }
        val again = Handback.once(app.database, "belege", "b-1") { runs++; """{"expenses":99}""" }
        assertEquals(1, runs)
        assertEquals(first, again)
        Handback.once(app.database, "belege", "b-2") { runs++; "{}" }
        assertEquals(2, runs)
    }

    @Test fun failedImportLeavesNoBatch() = runBlocking {
        runCatching { Handback.once(app.database, "belege", "b-x") { error("kaputt") } }
        var runs = 0
        Handback.once(app.database, "belege", "b-x") { runs++; "{}" }
        assertEquals("a failed import must be retryable", 1, runs)
    }

    @Test fun writesToModuleTablesNotifyTheApps() = runBlocking {
        val db = app.database
        de.chc.rechnung.verbund.ModuleChanges.install(app, db)
        db.bankCsvMappingDao().put(de.chc.rechnung.belege.BankCsvMapping("s", "{}"))
        val uri = VerbundChanges.changedUri(app.packageName, VerbundChanges.BELEGE)
        var notified = emptyList<android.net.Uri>()
        val until = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < until && uri !in notified) {
            db.invalidationTracker.refreshVersionsAsync()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(50)
            notified = Shadows.shadowOf(app.contentResolver).notifiedUris.map { it.uri }
        }
        assertTrue("$notified", uri in notified)
    }
}

@RunWith(AndroidJUnit4::class)
class Migration40Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrates39to40() {
        helper.createDatabase("m40.db", 39).close()
        helper.runMigrationsAndValidate("m40.db", 40, true, MIGRATION_39_40).close()
    }
}
