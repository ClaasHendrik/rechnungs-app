package de.chc.rechnung.termine

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import de.chc.verbund.KontorTermineContract
import java.time.LocalDate

/** The Termine DAO against Room (needs schema 41 with the three tables registered). TEST data only. */
@RunWith(AndroidJUnit4::class)
class AppointmentDaoTest {
    @Test fun rangeWorkersSkipsAndLinks() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.appointmentDao()
        val cid = db.customerDao().upsert(de.chc.rechnung.data.Customer(name = "TEST Kunde"))
        val d = { day: Int -> LocalDate.of(2026, 12, day) }
        val once = dao.upsert(Appointment(title = "TEST Lieferung", kind = TerminKind.LIEFERUNG, date = d(14), customerId = cid))
        val series = dao.upsert(Appointment(title = "TEST Wartung", date = d(1), repeatRule = TerminRepeat.WEEKLY, repeatUntil = d(31)))
        val job = dao.upsert(Appointment(title = "TEST Dach", date = d(10), endDate = d(12)))
        dao.upsert(Appointment(title = "TEST alt", date = d(1)))
        assertEquals(listOf(series, job, once), dao.touching(d(12), d(18)).map { it.id })
        dao.setWorkers(once, listOf("Klaus", " Klaus ", "", "Anna"))
        assertEquals(listOf("Anna", "Klaus"), dao.workers(listOf(once)).map { it.worker })
        assertEquals(listOf("Anna", "Klaus"), dao.knownWorkers())
        dao.addSkip(AppointmentSkip(series, d(15)))
        dao.addDone(AppointmentDone(series, d(8))); dao.addDone(AppointmentDone(series, d(8))); dao.addDone(AppointmentDone(series, d(22)))
        assertEquals(listOf(d(8), d(22)), dao.dones(listOf(series)).map { it.date }.sorted())
        dao.removeDone(series, d(22))
        assertEquals(listOf(d(8)), dao.dones(listOf(series)).map { it.date })
        val occ = KontorTermineContract.occurrences(dao.touching(d(12), d(18)).map(TermineMapping::termin), d(12), d(18), dao.skips(listOf(series)).map { KontorTermineContract.Skip(it.appointmentId, it.date.toString()) })
        assertEquals(listOf(d(12), d(14)), occ.map { it.day }) // job's last day, the delivery; the series' 15th is skipped
        assertEquals(1, dao.forCustomer(cid).size)
        // Deleting the customer keeps the appointment (only the link goes).
        db.customerDao().delete(db.customerDao().getById(cid)!!)
        assertNull(dao.getById(once)!!.customerId)
        dao.delete(once)
        assertEquals(emptyList<AppointmentWorker>(), dao.workers(listOf(once)))
        db.close()
    }
}
