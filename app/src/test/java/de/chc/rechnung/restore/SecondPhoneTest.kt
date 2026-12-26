/* One test per class: the app keeps its database per process. TEST data only. */
package de.chc.rechnung.restore

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.verbund.Handback
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.HandbackContent
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorZeitenContract as Z
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 772: after a move the same old data are handed back from two phones, to a Kontor that has records of its own. */
abstract class SecondPhone {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val day: LocalDate = LocalDate.of(2026, 12, 2)
    /** The answer, or Kontor's sentence. */
    protected abstract fun send(r: JSONObject, value: String): Any
    protected abstract fun held(): List<String>
    private fun request(batch: String, records: String?, version: String?) = JSONObject().put("batchId", batch).put("mode", "rows").apply {
        records?.let { put(HandbackContent.RECORDS, it) }; version?.let { put(HandbackContent.FINGERPRINT, it) } }
    private fun JSONObject.plain() = JSONObject(toString()).apply { remove(HandbackContent.FINGERPRINT) }.toString()

    protected fun check() {
        val first = send(request("TEST-1", "TEST-r", "TEST-v1"), "alt") as JSONObject
        assertEquals(listOf("alt"), held())
        assertEquals("the same phone again", first.toString(), send(request("TEST-1", "TEST-r", "TEST-v1"), "alt").toString())
        assertEquals("same data, second phone", first.toString(), send(request("TEST-2", "TEST-r", "TEST-v1"), "alt").toString())
        // Changed on the second phone, whichever number it has noted: a sentence, and Kontor stays as it is. Each time again.
        for (batch in listOf("TEST-1", "TEST-3", "TEST-3")) assertEquals(Handback.OTHER_VERSION, send(request(batch, "TEST-r", "TEST-v2"), "neu"))
        assertEquals(listOf("alt"), held())
        // An app before 772 says neither: only the number counts, as before.
        assertEquals(first.plain(), (send(request("TEST-1", null, null), "alt") as JSONObject).plain())
        send(request("TEST-old", null, null), "von 771"); assertEquals(listOf("alt", "von 771"), held())
        // … and its answer, stored without a fingerprint, is given to a newer app as well (the answer was lost, then the update came).
        assertEquals(JSONObject::class, send(request("TEST-old", "TEST-r2", "TEST-v3"), "von 771")::class); assertEquals(listOf("alt", "von 771"), held())
        // Other records are taken as always.
        send(request("TEST-5", "TEST-r5", "TEST-v5"), "weitere"); assertEquals(listOf("alt", "von 771", "weitere"), held())
    }
}

@RunWith(AndroidJUnit4::class)
class SecondPhoneZeitenTest : SecondPhone() {
    override fun send(r: JSONObject, value: String): Any {
        r.put("projects", ZeitenJson.array(listOf(Project(id = 1, name = "TEST Altbau", createdAt = 5)), ZeitenJson::project))
            .put("entries", ZeitenJson.array(listOf(TimeEntry(id = 1, projectId = 1, date = day, minutes = 60, description = value, createdAt = 6)), ZeitenJson::entry))
        return JSONObject(Z.json(KontorZeitenHandlers.call(app, Z.HANDBACK, r.toString()))!!).let { it.opt("error") ?: it.getJSONObject("ok") }
    }
    override fun held() = runBlocking { app.database.timeEntryDao().getAll().map { it.description }.filter { it != "TEST Kontor" }.sorted() }
    @Test fun hours() {
        runBlocking { val p = app.database.projectDao().upsert(Project(name = "TEST Kontor")); app.database.timeEntryDao().upsert(TimeEntry(projectId = p, date = day, minutes = 1, description = "TEST Kontor")) }
        check()
    }
}

@RunWith(AndroidJUnit4::class)
class SecondPhoneBelegeTest : SecondPhone() {
    override fun send(r: JSONObject, value: String): Any {
        r.put("expenses", BelegeJson.array(listOf(Expense(id = 1, date = day, supplier = value, gross = 50.0, createdAt = 6)), BelegeJson::expense))
        return JSONObject(KontorBelegeHandlers.call(app, B.HANDBACK, r.toString(), null)!!.getString(B.KEY_JSON)!!).let { it.opt("error") ?: it.getJSONObject("ok") }
    }
    override fun held() = runBlocking { app.database.expenseDao().getAll().map { it.supplier }.filter { it != "TEST Kontor" }.sorted() }
    private fun photo(text: String): String {
        val f = File(app.cacheDir, "TEST").apply { writeText(text) }
        val b = KontorBelegeHandlers.call(app, B.ADD_FILE, "TEST-foto.jpg", Bundle().apply { putParcelable(B.KEY_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) })
        return JSONObject(b!!.getString(B.KEY_JSON)!!).getString("ok")
    }
    @Test fun receipts() {
        runBlocking { app.database.expenseDao().upsert(Expense(date = day, supplier = "TEST Kontor", gross = 1.0)) }
        check()
        // A photo sent again after a refusal is not stored once more, also when its name was taken.
        val one = photo("TEST eins"); val two = photo("TEST zwei"); assertNotEquals(one, two)
        repeat(3) { assertEquals(two, photo("TEST zwei")); assertEquals(one, photo("TEST eins")) }
    }
}
