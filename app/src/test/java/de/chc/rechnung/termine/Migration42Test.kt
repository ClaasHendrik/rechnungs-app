package de.chc.rechnung.termine

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Schema 42: per-date done marks; validated against 42.json, appointments stay, deleting one removes its marks. */
@RunWith(AndroidJUnit4::class)
class Migration42Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrates41to42() {
        helper.createDatabase("m42.db", 41).use {
            it.execSQL("INSERT INTO appointments (id, title, kind, date, addressMode, street, houseNumber, postalCode, city, notes, status, phoneCalendar, createdAt) " +
                "VALUES (1, 'TEST Wartung', 'TERMIN', 20440, 'NONE', '', '', '', '', '', 'GEPLANT', 0, 1)")
        }
        helper.runMigrationsAndValidate("m42.db", 42, true, MIGRATION_41_42).use { db ->
            db.query("SELECT COUNT(*) FROM appointments").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            db.execSQL("PRAGMA foreign_keys = ON")
            db.execSQL("INSERT INTO appointment_dones (appointmentId, date) VALUES (1, 20447)")
            db.execSQL("DELETE FROM appointments WHERE id = 1")
            db.query("SELECT COUNT(*) FROM appointment_dones").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
