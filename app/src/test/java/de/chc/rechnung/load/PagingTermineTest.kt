package de.chc.rechnung.load

import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.termine.Appointment
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.termine.KontorTermineSource
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/** The Termine app's real client against Kontor's real provider: a long range comes whole and in order. TEST data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PagingTermineTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val from = LocalDate.of(2026, 1, 1)
    private val to = LocalDate.of(2027, 12, 31)
    private var pages = 0

    @Before fun up() {
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).signatures = arrayOf(Signature("00ff00ff"))
        runBlocking {
            val dao = app.database.appointmentDao()
            for (i in 0 until 350) {
                val series = i % 40 == 0
                val id = dao.upsert(Appointment(title = "TEST Termin $i", date = from.plusDays((i * 13 % 300).toLong()),
                    startMinute = if (i % 3 == 0) null else i * 17 % 600, repeatRule = if (series) "WEEKLY" else null))
                if (series) app.database.openHelper.writableDatabase.execSQL(
                    "INSERT INTO appointment_skips (appointmentId, date) VALUES ($id, ${from.plusDays((i * 13 % 300 + 7).toLong()).toEpochDay()})")
            }
        }
    }

    @After fun fresh() = AppDatabase.closeAndReset()

    private fun source(answers: (Long) -> Boolean = { true }, older: Boolean = false) = KontorTermineSource(app) { pkg, method, arg, extras ->
        pages++
        if (!answers(VerbundPaging.request(extras)!!.after)) null else Verbund.call(app, pkg, method, arg, if (older) null else extras)
    }

    private fun whole() = C.week(C.json(Verbund.call(app, app.packageName, C.LIST, C.rangeJson(C.Range(from.toString(), to.toString())), null)))!!

    @Test fun aLongRangeComesWholeInKontorsOrder() = runBlocking {
        val expected = whole()
        val got = source().week(from, to)!!
        assertEquals(350, got.termine.size)
        assertEquals(expected.termine, got.termine)
        assertEquals(expected.skips.sortedBy { it.id }, got.skips.sortedBy { it.id })
        assertEquals(9, got.skips.size)
        assertEquals(4, pages)
    }

    @Test fun aFailedPageGivesNoWeek() = runBlocking {
        assertNull(source(answers = { it == 0L }).week(from, to))
    }

    @Test fun anOlderKontorStillAnswersEverythingAtOnce() = runBlocking {
        assertEquals(whole().termine, source(older = true).week(from, to)!!.termine)
        assertEquals(1, pages)
    }
}
