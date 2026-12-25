package de.chc.zeiten

import android.os.Bundle
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.zeiten.DraftInvoiceFromProject
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Kontor and the Zeiten app change the same hours: before every single call, and both at full speed. TEST data only. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class TwoAtOnceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private lateinit var kontor: FakeKontor
    private var project = 0L
    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(77L, 88L, 99L).map { C.Invoice(it, "", "DRAFT", "2026-12-01", 5) }))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }
    @After fun reset() = kontor.uninstall()
    private val dao get() = kontor.db.timeEntryDao()
    private fun entry(minutes: Int, id: Long = 0, at: Long = 0) = TimeEntry(id = id, projectId = project, date = day, minutes = minutes, productId = 9, hourlyRateNet = 45.0, description = "TEST", createdAt = at)
    private fun entries() = runBlocking { dao.forProject(project) }
    private fun start(vararg minutes: Int, order: Boolean = true): List<Long> = runBlocking {
        kontor = FakeKontor(app, ::others).install(); project = kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = if (order) 3 else null))
        minutes.map { dao.upsert(entry(it)) }
    }
    /** Kontor's own matching, in one transaction as there: up to 480 minutes on invoice 77, the rest an entry of its own. */
    private suspend fun kontorMatches() = kontor.db.withTransaction {
        var room = 480 - dao.forProject(project).filter { it.invoiceId == 77L }.sumOf { it.minutes }
        for (e in dao.forProject(project).filter { it.invoiceId == null }) {
            if (room <= 0) break
            if (e.minutes <= room) { dao.upsert(e.copy(invoiceId = 77)); room -= e.minutes } else { dao.upsertAll(listOf(e.copy(minutes = room, invoiceId = 77), e.copy(id = 0, minutes = e.minutes - room))); room = 0 }
        }
    }
    /** [meanwhile] happens in Kontor right before call [at]; [lost]: the answer of call [at] never comes back, although it was done. */
    private fun <R> atCall(at: Int, meanwhile: (suspend () -> Unit)?, lost: Boolean = false, change: suspend () -> R): Pair<Int, Result<R>> = runBlocking {
        val real = app.database.call; var calls = 0
        app.database.call = { m, a, e -> val now = m == C.DAO && ++calls == at; if (now) meanwhile?.let { runBlocking { it() } }; real(m, a, e).let { if (now && lost) null else it } }
        val r = runCatching { change() }; app.database.call = real; calls to r
    }
    private fun say(e: Throwable?) = e?.let { it.javaClass.simpleName + ": " + it.message?.take(60) } ?: "ok"

    /** What is deleted must be said to be deleted. */
    @Test fun deletedWhileKontorChangesTheOthers() {
        val wrong = mutableListOf<String>(); var at = 1
        while (true) {
            val ids = start(300, 200, 100); runBlocking { kontorMatches() }
            val (calls, r) = atCall(at, { dao.forProject(project).firstOrNull { it.id != ids[0] && it.invoiceId == 77L }?.let { o -> dao.upsert(o.copy(minutes = o.minutes + 15)) } }) { Zeiten.deleteEntry(app, ids[0]) }
            val gone = entries().none { it.id == ids[0] }
            println("ATONCE delete, before call $at: said ${say(r.exceptionOrNull())}, gone $gone, now ${entries().map { "${it.minutes}/${it.invoiceId}" }}")
            if (r.isFailure && gone) wrong += "call $at"
            kontor.uninstall(); if (calls < at) break; at++
        }
        start(1); assertEquals("said not deleted, but gone", emptyList<String>(), wrong)
    }

    /** Deleted by Kontor while the app stores a note: what happens to the entry? */
    @Test fun deletedByKontorInBetween() {
        for (at in 1..6) { val id = start(600, order = false)[0]
            val (calls, r) = atCall(at, { dao.delete(id) }) { Zeiten.saveEntries(app, entry(600, id).copy(description = "TEST neu"), listOf(""), opened = entry(600, id)) }
            println("ATONCE Kontor deletes before call $at of $calls: said ${say(r.exceptionOrNull())}, there ${entries().map { "${it.minutes} ${it.description}" }}"); if (at < 6) kontor.uninstall() }
    }

    /** One draft at most, and every open hour on it or still open. */
    @Test fun billedWhileKontorChanges() {
        for ((name, meanwhile) in listOf<Pair<String, suspend () -> Unit>>("matches" to ::kontorMatches, "bills" to { dao.markBilled(dao.forProject(project).filter { it.invoiceId == null }.map { it.id }, 88) },
            "longer" to { val e = dao.forProject(project).last(); if (e.minutes < 700) dao.upsert(e.copy(minutes = 700)) })) {
            var at = 1
            while (true) {
                start(600, 90); val before = entries().sumOf { it.minutes }; val drafts = mutableListOf<Double>()
                val creator = DraftInvoiceFromProject { _, _, lines, _, _, _, _ -> drafts += lines.sumOf { it.quantity }; 99L }
                val (calls, r) = atCall(at, meanwhile) { Zeiten.createInvoice(app, project, Zeiten.InvoiceMode.entries.first(), creator) }
                val on = entries().filter { it.invoiceId == 99L }.sumOf { it.minutes }
                println("ATONCE bill, Kontor $name before call $at: ${say(r.exceptionOrNull())}, drafts $drafts h, on 99 ${on / 60.0} h, ${entries().map { "${it.minutes}/${it.invoiceId}" }}")
                assertTrue("$name, call $at: ${drafts.size} drafts", drafts.size <= 1)
                if (name != "longer") assertEquals("$name, call $at", before, entries().sumOf { it.minutes })
                kontor.uninstall(); if (calls < at) break; at++
            }
        }
        start(1)
    }

    /** The answer to each call lost once, then the user presses save again. */
    @Test fun answerLostThenAgain() {
        for ((name, minutes, note) in listOf(Triple("note", 600, "TEST neu"), Triple("length", 660, "TEST"))) {
            var at = 1
            while (true) {
                val id = start(600)[0]
                val save: suspend () -> List<Long> = { Zeiten.saveEntries(app, entry(minutes, id).copy(description = note), listOf(""), opened = entry(600, id)) }
                val (calls, r) = atCall(at, null, lost = true, save); val again = runBlocking { runCatching { save() } }
                runBlocking { Zeiten.coverIfPossible(app, project) }
                println("ATONCE $name, answer $at lost: ${say(r.exceptionOrNull())} | again ${say(again.exceptionOrNull())} | ${entries().map { "${it.minutes}/${it.invoiceId}/${it.description}" }}")
                assertTrue("$name, answer $at: ${entries()}", entries().sumOf { it.minutes } == minutes || again.isFailure && entries().sumOf { it.minutes } == 600)
                kontor.uninstall(); if (calls < at) break; at++
            }
        }
        start(1)
    }

    /** Both at full speed: matching on both sides, notes, new hours, Kontor's releases. No minute more or less than entered, never more than 8 hours with the order. */
    @Test fun bothAtFullSpeed() {
        val saved = AtomicInteger(); val refused = AtomicInteger()
        for (seed in 1..40) {
            val r = Random(seed); start(600, 90, 45); val added = AtomicInteger(735)
            runBlocking(Dispatchers.IO) { listOf(
                async { repeat(12) { kontorMatches(); if (Random.nextInt(3) == 0) kontor.db.withTransaction { dao.releaseInvoice(77) } } },
                async { val x = Random(r.nextInt()); repeat(12) {
                    runCatching { when (x.nextInt(3)) {
                        0 -> { val e = entries().random(x); Zeiten.saveEntries(app, e.copy(description = "TEST $it"), listOf(""), opened = e) }
                        1 -> { Zeiten.saveEntries(app, entry(30), listOf("")); added.addAndGet(30) }
                        else -> Zeiten.coverIfPossible(app, project)
                    } }.onSuccess { saved.incrementAndGet() }.onFailure { refused.incrementAndGet() } } }).awaitAll() }
            runBlocking { kontorMatches() }
            assertEquals("run $seed: ${entries()}", added.get(), entries().sumOf { it.minutes })
            assertTrue("run $seed: with the order", entries().filter { it.invoiceId == 77L }.sumOf { it.minutes } <= 480)
            kontor.uninstall()
        }
        println("ATONCE full speed: saved ${saved.get()}, refused ${refused.get()}"); start(1)
    }
}
