package de.chc.belege

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import de.chc.rechnung.TransferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 772: what a move from phone to phone takes along. A new folder or database makes this test fail on purpose. TEST data only. */
@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
@org.robolectric.annotation.Config(sdk = [34])
class BelegeTransferRulesTest {
    private val rules = TransferRules()

    @Test fun theListIsUsedAndNothingGoesToACloud() {
        assertTrue("android:dataExtractionRules=\"@xml/data_extraction_rules\"" in rules.manifest)
        assertTrue("android:allowBackup=\"false\"" in rules.manifest); assertFalse(rules.cloud)
    }
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun allOfTheOldDataMoves() {
        for (d in listOf("belege.db", "belege.db-wal", "belege.db-shm")) assertTrue(d, rules.moves("database", d))
        for (f in listOf("datastore/belege_settings.preferences_pb", "unfinished/expense.bin", "belege/TEST.jpg")) assertTrue(f, rules.moves("file", f))
        for (p in listOf("kontor_handback", "kontor_handover", "verbund_requests")) assertTrue(p, rules.moves("sharedpref", "$p.xml"))
        assertTrue("android:hasFragileUserData=\"true\"" in rules.manifest)
    }
    @Test fun nothingIsForgotten() = assertEquals(setOf<String>(), rules.namedInSources().filterNot { rules.moves(if (it.endsWith(".db")) "database" else "file", it) }.toSet())

    /** The files of this phone, copied by the rules: on the new phone all rows are there, and the hand-back has the same number. */
    @Test fun theCopyHoldsEveryRowAndTheBatch(): Unit = runBlocking(Dispatchers.IO) {
        val kontor = FakeKontor(app).install()
        run {
            for (i in 1L..2L) app.localDatabase.expenseDao().upsert(Expense(id = i, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0, fileName = "TEST$i.jpg")); File(app.filesDir, "belege").mkdirs(); for (i in 1..2) File(app.filesDir, "belege/TEST$i.jpg").writeText("TEST $i")
            val sent = mutableListOf<String>()
            kontor.handback = { sent += it.getString("batchId"); null } // the answer is lost
            runCatching { KontorHandback.run(app) }
            val new = File(app.cacheDir, "new-phone").apply { deleteRecursively() }
            rules.copy(app.dataDir, new)
            val rows = SQLiteDatabase.openDatabase(File(new, "databases/belege.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { d ->
                d.rawQuery("SELECT COUNT(*) FROM expenses", null).use { c -> c.moveToFirst(); c.getInt(0) } }
            assertEquals(2, rows); assertEquals(1, sent.size)
            assertTrue(sent.single() in File(new, "shared_prefs/kontor_handback.xml").readText())
            assertEquals("TEST 2", File(new, "files/belege/TEST2.jpg").readText())
        }
    }

    /** The copy was made before the first hand-back, so no number was noted yet: it still gets the one the old phone used. */
    @Test fun twoPhonesHaveTheSameNumber(): Unit = runBlocking(Dispatchers.IO) {
        val kontor = FakeKontor(app).install()
        run {
            for (i in 1L..2L) app.localDatabase.expenseDao().upsert(Expense(id = i, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0, fileName = "TEST$i.jpg")); File(app.filesDir, "belege").mkdirs(); for (i in 1..2) File(app.filesDir, "belege/TEST$i.jpg").writeText("TEST $i")
            val sent = mutableListOf<String>()
            kontor.handback = { sent += it.getString("batchId"); null }
            runCatching { KontorHandback.run(app) }
            app.getSharedPreferences("kontor_handback", 0).edit().clear().commit()
            runCatching { KontorHandback.run(app) }
            assertEquals(2, sent.size); assertEquals(1, sent.distinct().size)
            app.getSharedPreferences("kontor_handback", 0).edit().clear().commit(); app.localDatabase.expenseDao().upsert(Expense(id = 3, date = LocalDate.of(2026, 12, 3), supplier = "TEST Baumarkt", gross = 5.0))
            runCatching { KontorHandback.run(app) }
            assertEquals("other data, other number", 2, sent.distinct().size)
            app.getSharedPreferences("kontor_handback", 0).edit().putString("batchId", "TEST-noted-by-771").commit()
            runCatching { KontorHandback.run(app) }
            assertEquals("TEST-noted-by-771", sent.last())
        }
    }
}
