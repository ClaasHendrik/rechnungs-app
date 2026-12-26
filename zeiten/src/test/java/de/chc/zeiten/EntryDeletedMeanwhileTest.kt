package de.chc.zeiten

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.NotOfferedAgain
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/** A time entry open in the Zeiten app is deleted in Kontor meanwhile: it stays deleted, whatever Kontor is installed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EntryDeletedMeanwhileTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var real: (String, String?, Bundle?) -> Bundle?
    private val gone = "Dieser Zeiteintrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val calls = mutableListOf<String>()
    private fun op(m: String, a: String?) = if (m == C.DAO) JSONObject(a!!).getString("op") else m
    private fun all() = runBlocking { kontor.db.timeEntryDao().getAll() }
    private fun opened() = runBlocking {
        val p = kontor.db.projectDao().upsert(Project(name = "TEST Dach"))
        app.database.timeEntryDao().getById(kontor.db.timeEntryDao().upsert(TimeEntry(projectId = p, date = LocalDate.of(2026, 12, 1), minutes = 60)))!!
    }
    private fun save(e: TimeEntry) = runBlocking { runCatching { Zeiten.saveEntries(app, e.copy(description = "TEST neu"), listOf("TEST Anna"), opened = e) }.exceptionOrNull() }

    @Before fun setUp() { kontor = FakeKontor(app).install(); real = app.database.call; app.database.call = { m, a, e -> calls += op(m, a); real(m, a, e) } }

    /** The app notices it itself and sends nothing, so an older Kontor, which would store it again, is not asked. */
    @Test fun anOlderKontorIsNotEvenAsked() {
        val e = opened(); runBlocking { kontor.db.timeEntryDao().delete(e.id) }; calls.clear()
        val x = save(e); assertEquals(gone, x?.message); assertTrue(x is Zeiten.Locked && x is NotOfferedAgain)
        assertEquals(0, all().size); assertEquals(listOf(C.ENTRY_BY_ID), calls)
    }
    @Test fun deletedInTheLastMoment() {
        val e = opened()
        app.database.call = { m, a, x -> if (op(m, a) == C.ENTRY_UPSERT) runBlocking { kontor.db.timeEntryDao().delete(e.id) }; real(m, a, x) }
        assertEquals(gone, save(e)?.message); assertEquals(0, all().size)
    }
    @Test fun noAnswerIsNoDeletion() {
        val e = opened(); app.database.call = { _, _, _ -> null }
        assertEquals(C.NO_KONTOR, save(e)?.message); assertEquals(1, all().size)
    }
    @Test fun aLostAnswer() {
        val e = opened(); app.database.call = { m, a, x -> real(m, a, x).takeIf { op(m, a) != C.ENTRY_UPSERT } }
        assertTrue(save(e)?.message != gone); app.database.call = real
        assertEquals(null, save(e)); assertEquals(listOf("TEST neu"), all().map { it.description })
    }
}
