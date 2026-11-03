package de.chc.rechnung

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.MIGRATION_9_10
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 0.6.0 → 0.6.1 database update keeps all data and splits street + house number (checked against schema 10). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate9To10() {
        helper.createDatabase("m.db", 9).apply {
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (1, 'Schmitt', 'Totenkopfstr. 9a', '67487', 'St. Martin', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (2, 'Mader', 'Haus Mittel', '67471', 'Iggelbach', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m.db", 10, true, MIGRATION_9_10)
        db.query("SELECT street, houseNumber, customerNumber FROM customers ORDER BY id").use { c ->
            c.moveToFirst(); assertEquals("Totenkopfstr.", c.getString(0)); assertEquals("9a", c.getString(1)); assertEquals(true, c.isNull(2))
            c.moveToNext(); assertEquals("Haus Mittel", c.getString(0)); assertEquals("", c.getString(1))
        }
    }
}
