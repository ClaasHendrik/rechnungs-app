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
    @Test fun twoPhonesSayTheSameAboutTheSameData(): Unit = runBlocking(Dispatchers.IO) {
        val kontor = FakeKontor(app).install()
        run {
            for (i in 1L..2L) app.localDatabase.expenseDao().upsert(Expense(id = i, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0, fileName = "TEST$i.jpg")); File(app.filesDir, "belege").mkdirs(); for (i in 1..2) File(app.filesDir, "belege/TEST$i.jpg").writeText("TEST $i")
            val sent = mutableListOf<org.json.JSONObject>()
            fun other(phone: Boolean = true) { if (phone) app.getSharedPreferences("kontor_handback", 0).edit().clear().commit(); runCatching { KontorHandback.run(app) } }
            fun values(key: String) = sent.map { it.getString(key) }.distinct().size
            fun sql(q: String) = app.localDatabase.openHelper.writableDatabase.execSQL(q)
            kontor.handback = { sent += it; null }
            other(); other(); assertEquals(2, sent.size)
            for (k in listOf("batchId", "records", "fingerprint")) assertEquals("same data: $k", 1, values(k))
            // One value differs: the same records in another version, and another number for a Kontor that knows only that.
            sql("UPDATE expenses SET supplier = 'TEST anders' WHERE id = 1"); other()
            assertEquals(listOf(2, 1, 2), listOf(values("batchId"), values("records"), values("fingerprint")))
            app.localDatabase.expenseDao().upsert(Expense(id = 3, date = LocalDate.of(2026, 12, 3), supplier = "TEST Baumarkt", gross = 5.0)); other()
            assertEquals("other records", 2, values("records"))
            // Noted once, all stay: a number of 771, and the values it was sent with.
            app.getSharedPreferences("kontor_handback", 0).edit().clear().putString("batchId", "TEST-noted-by-771").commit()
            other(false); other(false); assertEquals(listOf("TEST-noted-by-771", "TEST-noted-by-771"), sent.takeLast(2).map { it.getString("batchId") })
            assertEquals(1, sent.takeLast(2).map { it.getString("fingerprint") }.distinct().size)
            // Kontor refuses another version: its sentence is said, and everything stays here.
            kontor.handback = { org.json.JSONObject().put("error", "TEST Diese Daten sind schon da.") }
            assertEquals("TEST Diese Daten sind schon da.", runCatching { KontorHandback.run(app) }.exceptionOrNull()?.message)
            assertEquals(3, app.localDatabase.expenseDao().getAll().size)
        }
    }
}
