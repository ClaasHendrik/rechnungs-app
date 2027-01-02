package de.chc.rechnung.restore

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.backup.BackupContents
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.MemoryBlob
import de.chc.rechnung.termine.Appointment
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.rechnung.verbund.RestoreMark
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorMark
import de.chc.verbund.Verbund
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.concurrent.thread
import de.chc.verbund.KontorEinkaufContract as Einkauf
import de.chc.verbund.KontorKontakteContract as Kontakte
import de.chc.verbund.KontorTermineContract as Termine
import de.chc.verbund.KontorZeitenContract as Zeiten

/**
 * After a restore the numbers can belong to other records. A save from a page an extra app opened before must then write
 * nothing: the extra apps call through [Verbund.call] into Kontor's real provider here. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class RestoreMarkTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day: LocalDate = LocalDate.of(2026, 12, 21)

    @Before fun provider() {
        AppDatabase.closeAndReset()
        KontorMark.reset()
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
    }
    @After fun clean() {
        KontorMark.reset()
        AppDatabase.closeAndReset()
    }

    private fun call(method: String, arg: String? = null, extras: Bundle? = null) = Verbund.call(app, app.packageName, method, arg, extras)
    /** As an app of before 773 calls: no mark. */
    private fun oldApp(method: String, arg: String? = null) = app.contentResolver.call(Verbund.providerUri(app.packageName), method, arg, null)

    private class Records(val supplier: Long, val project: Long, val appointment: Long, val order: Long)

    private suspend fun seed(): Records {
        val supplier = app.database.customerDao().upsert(Customer(name = "TEST Holzhof Kern"))
        val customer = app.database.customerDao().upsert(Customer(name = "TEST Familie Brandt"))
        val order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0,
            description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 90.0, taxRateType = TaxRateType.STANDARD)))
        val project = app.database.projectDao().upsert(Project(name = "TEST Dachstuhl"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = 60, description = "TEST Aufbau"))
        val appointment = app.database.appointmentDao().upsert(Appointment(title = "TEST Liefern", date = day, customerId = customer, orderId = order))
        return Records(supplier, project, appointment, order)
    }

    /** The four writes M named, as the extra apps send them. */
    private fun writes(r: Records) = listOf(
        Zeiten.DAO to JSONObject().put("op", Zeiten.PROJECT_DELETE).put("id", r.project).toString(),
        Einkauf.SAVE_SUPPLIER to Einkauf.supplierJson(Einkauf.Supplier(id = r.supplier, name = "TEST Anderer Name")),
        Termine.DONE to Termine.doneJson(Termine.Done(id = r.appointment, date = day.toString(), orderDelivered = true)),
        Kontakte.SUPPLEMENT to Kontakte.supplementJson(Kontakte.Supplement(id = r.supplier, phone = "0000 123456")),
    )

    private suspend fun state(r: Records): List<Any?> = listOf(
        app.database.customerDao().getById(r.supplier)?.let { it.name to it.phone },
        app.database.projectDao().getById(r.project)?.name,
        app.database.timeEntryDao().getAll().size,
        app.database.appointmentDao().getById(r.appointment)?.status,
        app.database.orderDao().getById(r.order)?.geliefertAt,
        app.database.invoiceDao().getAll().size,
    )

    private suspend fun restoreOwnBackup() = BackupService.restore(app, opened(app, backupFile(app, null), null))

    @Test fun afterARestoreTheOldPagesWriteNothing(): Unit = runBlocking {
        val r = seed()
        assertNotNull(call(Verbund.METHOD_CONTRACT))
        val before = KontorMark.current()!!
        restoreOwnBackup()
        val untouched = state(r)
        for ((method, arg) in writes(r)) {
            assertNull(method, call(method, arg))
            assertEquals(method, untouched, state(r))
        }
        assertTrue(KontorMark.stale.value)
        assertEquals(before, KontorMark.current())
        // Reading still works under the old mark – nothing is written by it.
        assertNotNull(call(Termine.GET, r.appointment.toString()))

        // Pages dropped, notice not yet seen: what a dropped page still had under way stays refused.
        KontorMark.startAnew()
        assertFalse(KontorMark.stale.value)
        for ((method, arg) in writes(r)) assertNull(method, call(method, arg))
        assertEquals(untouched, state(r))
        assertFalse("already handled", KontorMark.stale.value)

        // Seen: from now on it writes again.
        KontorMark.confirm()
        for ((method, arg) in writes(r).reversed()) assertNotNull(method, call(method, arg))
        assertNotEquals(untouched, state(r))
        assertNull(app.database.projectDao().getById(r.project))
    }

    @Test fun anAppThatSendsNoMarkWritesAsBefore(): Unit = runBlocking {
        val r = seed()
        restoreOwnBackup()
        for ((method, arg) in writes(r)) assertFalse(method, oldApp(method, arg)!!.getBoolean(KontorMark.KEY_REFUSED))
        assertNull(app.database.projectDao().getById(r.project))
        assertEquals("TEST Anderer Name", app.database.customerDao().getById(r.supplier)!!.name)
    }

    @Test fun theMarkIsNewAfterEveryRestoreAndIsInNoBackup(): Unit = runBlocking {
        seed()
        val first = RestoreMark.current(app)
        val backup = backupFile(app, null)
        ZipFile(backup).use { zip -> assertTrue(zip.entries().asSequence().none { "restore-mark" in it.name }) }
        BackupService.restore(app, opened(app, backup, null))
        val second = RestoreMark.current(app)
        BackupService.restore(app, opened(app, backup, null))
        val third = RestoreMark.current(app)
        assertEquals(3, setOf(first, second, third).size)
        assertEquals(third, call(Verbund.METHOD_CONTRACT)!!.getString(KontorMark.KEY_MARK))
    }

    @Test fun aRestoreThatFailsBeforeTheDataKeepsTheMark(): Unit = runBlocking {
        seed()
        val first = RestoreMark.current(app)
        val good = opened(app, backupFile(app, null), null)
        val broken = BackupContents(good.manifest, MemoryBlob("TEST no database".toByteArray()), good.settingsJson, good.files, good.readableJson)
        assertTrue(runCatching { BackupService.restore(app, broken) }.isFailure)
        assertEquals(first, RestoreMark.current(app))
        // And the writes are not left waiting behind it.
        assertNotNull(call(Zeiten.DAO, JSONObject().put("op", Zeiten.PROJECT_DELETE).put("id", 4711).toString()))
    }

    /** A write under way is wholly before the restore; one that arrives meanwhile comes after it and is refused. */
    @Test fun writesAndARestoreTakeTurns(): Unit = runBlocking {
        val mark = RestoreMark.current(app)
        val inside = CountDownLatch(1)
        val done = java.util.Collections.synchronizedList(mutableListOf<String>())
        val writer = thread { RestoreMark.writing { inside.countDown(); Thread.sleep(300); done += "write" } }
        assertTrue(inside.await(5, TimeUnit.SECONDS))
        val release = CompletableDeferred<Unit>()
        val restore = async(Dispatchers.IO) { RestoreMark.restoring { done += "restore"; RestoreMark.renew(app); release.await() } }
        delay(600)
        assertEquals(listOf("write", "restore"), done.toList())
        var seen = ""
        val late = thread { RestoreMark.writing { seen = RestoreMark.current(app); done += "late" } }
        delay(200)
        assertEquals(listOf("write", "restore"), done.toList())
        release.complete(Unit)
        restore.await(); late.join(5000); writer.join(5000)
        assertEquals(listOf("write", "restore", "late"), done.toList())
        assertNotEquals(mark, seen)
    }
}
