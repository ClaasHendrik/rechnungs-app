/* One test per class: the app keeps its database per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.safety

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Which parts of Kontor other apps can reach at all: a new open door has to be added here on purpose. */
@RunWith(AndroidJUnit4::class)
class ConnectionDoorsTest {
    /** Reachable without our permission, on purpose: the start screen, and the entrance for opened and shared files (shown before saving). */
    private val open = setOf("de.chc.rechnung.MainActivity", "de.chc.rechnung.OpenFileActivity")

    @Test fun onlyKnownDoorsAreOpen() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES or PackageManager.GET_PROVIDERS or
            PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PERMISSIONS)
        val doors = buildList {
            info.activities.orEmpty().filter { it.exported }.forEach { add(it.name to it.permission) }
            info.services.orEmpty().filter { it.exported }.forEach { add(it.name to it.permission) }
            info.receivers.orEmpty().filter { it.exported }.forEach { add(it.name to it.permission) }
            info.providers.orEmpty().filter { it.exported }.forEach { add(it.name to it.readPermission); add(it.name to it.writePermission) }
        }
        val ours = info.permissions.orEmpty().single { it.name.endsWith("permission.VERBUND") }
        assertEquals(android.content.pm.PermissionInfo.PROTECTION_SIGNATURE, ours.protection)
        // Test tools bring their own start screens into the test build only.
        val unprotected = doors.filter { it.second == null && !it.first.startsWith("androidx.") }.map { it.first }.toSet()
        assertEquals(open, unprotected)
        doors.filter { it.first.startsWith("de.chc.") && it.first !in open }.forEach { assertEquals(it.first, ours.name, it.second) }
        assertFalse("Kontor never goes online", "android.permission.INTERNET" in info.requestedPermissions.orEmpty())
        assertEquals("no Android cloud backup", 0, app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}

/** The same hand-back arriving several times at once is taken over once. */
@RunWith(AndroidJUnit4::class)
class HandbackAtOnceTest {
    @Test fun oneBatchIsImportedOnce(): Unit = runBlocking {
        val req = JSONObject().put("batchId", "TEST-batch").put("mode", "rows").put("expenses",
            JSONArray().put(BelegeJson.expense(Expense(id = 7, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0)))).toString()
        val answers = List(6) { async(Dispatchers.IO) { KontorBelegeHandlers.call(app, KontorBelegeContract.HANDBACK, req, null)!!.getString(KontorBelegeContract.KEY_JSON) } }.awaitAll()
        assertEquals("every caller gets the same answer", 1, answers.toSet().size)
        assertTrue(JSONObject(answers.first()!!).has("ok"))
        assertEquals(1, app.database.expenseDao().getAll().size)
        for (name in listOf("../x", "a/b", "..", ".", "a\\b", " "))
            assertTrue(name, JSONObject(KontorBelegeHandlers.call(app, KontorBelegeContract.ADD_FILE, name, Bundle())!!.getString(KontorBelegeContract.KEY_JSON)!!).has("error"))
    }
}
