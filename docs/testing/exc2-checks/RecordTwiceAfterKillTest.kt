package de.chc.einkauf

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.PendingRequests
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import de.chc.verbund.KontorEinkaufContract as C

/** For einkauf/src/test/java/de/chc/einkauf, on 983af234: the app is ended after Kontor has answered; supplierKilled, articleKilled and orderKilled are red there. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class RecordTwiceAfterKillTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private var registry by androidx.compose.runtime.mutableStateOf<androidx.compose.runtime.saveable.SaveableStateRegistry?>(androidx.compose.runtime.saveable.SaveableStateRegistry(emptyMap()) { true })
    private var kept: Map<String, List<Any?>> = emptyMap()
    /** The app goes to the background: Android keeps the state of the page now. */
    private fun background() = rule.runOnIdle {
        val b = Bundle(); registry!!.performSave().forEach { (k, v) -> @Suppress("UNCHECKED_CAST") b.putParcelableArrayList(k, (if (v is ArrayList<*>) v else ArrayList(v)) as ArrayList<android.os.Parcelable?>) }
        val out = android.os.Parcel.obtain(); b.writeToParcel(out, 0); val bytes = out.marshall(); out.recycle()
        val p = android.os.Parcel.obtain(); p.unmarshall(bytes, 0, bytes.size); p.setDataPosition(0)
        val c = Bundle.CREATOR.createFromParcel(p).apply { classLoader = rule.activity.classLoader }
        @Suppress("DEPRECATION") run { kept = c.keySet().associateWith { c.getParcelableArrayList<android.os.Parcelable>(it) as List<Any?> } }
    }
    /** Android ends the app; the user comes back and gets the page as it was kept. */
    private fun killedAndBack() { registry = null; rule.waitForIdle(); registry = androidx.compose.runtime.saveable.SaveableStateRegistry(kept) { true }; rule.waitForIdle() }
    private val fake = FakeEinkaufSource()

    /** Kontor as it is: a key it knows gets the first answer again. */
    private val answers = HashMap<String, String>()
    @Volatile private var asked = 0
    @Volatile private var onTheWay = CountDownLatch(0)
    @Volatile private var lost = false
    @Volatile private var keys = true
    @Volatile private var refuse = false
    private fun kontor(method: String, arg: String?, extras: Bundle): Bundle? {
        val json = synchronized(answers) {
            answers.getOrPut(if (keys) extras.getString(PendingRequests.EXTRA)!! else java.util.UUID.randomUUID().toString()) {
                if (refuse) return Bundle().apply { putString(C.KEY_JSON, C.errorJson("TEST abgelehnt")) }.also { asked++; onTheWay.await() }
                C.okJson(runBlocking {
                    when (method) {
                        C.SAVE_SUPPLIER -> C.supplierJson(fake.saveSupplier(C.supplier(arg)!!).value!!)
                        C.SAVE_ARTICLE -> C.articleJson(fake.saveArticle(C.articleUse(arg)!!).value!!)
                        C.SAVE_SOURCE -> C.sourceJson(fake.saveSource(C.source(arg)!!).value!!)
                        C.SAVE_ORDER -> C.orderJson(fake.saveOrder(C.order(arg)!!).value!!)
                        else -> error(method)
                    }
                })
            }
        }
        val answer = Bundle().apply { putString(C.KEY_JSON, json) }.takeIf { !lost }
        val wait = onTheWay
        asked++
        wait.await()
        return answer
    }

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        val pm = shadowOf(app.packageManager)
        val key = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        pm.installPackage(PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key
            applicationInfo = ApplicationInfo().apply { packageName = "de.chc.rechnung" } })
        val real = KontorEinkaufSource(app) { _, method, arg, extras -> kontor(method, arg, extras) }
        app.source = object : EinkaufSource by fake {
            override suspend fun saveSupplier(s: C.Supplier) = real.saveSupplier(s)
            override suspend fun saveArticle(a: C.ArticleUse) = real.saveArticle(a)
            override suspend fun saveSource(s: C.Source) = real.saveSource(s)
            override suspend fun saveOrder(o: C.Order) = real.saveOrder(o)
        }
        app.kontor = { KontorState.CONNECTED }
        rule.setContent { val r = registry; if (r != null) androidx.compose.runtime.CompositionLocalProvider(androidx.compose.runtime.saveable.LocalSaveableStateRegistry provides r) { RechnungTheme { EinkaufRoot(onExit = {}) } } }
        rule.waitForIdle()
    }

    private fun field(label: String) = hasSetTextAction() and hasText(label, substring = true)
    private fun type(label: String, value: String) { rule.onNode(field(label)).performScrollTo().performTextInput(value); rule.waitForIdle() }
    private fun tap(text: String) { rule.onNodeWithText(text, useUnmergedTree = true).performClick(); rule.waitForIdle() }
    private fun scrollTap(text: String) { rule.onNodeWithText(text).performScrollTo().performClick(); rule.waitForIdle() }
    private fun shown(m: SemanticsMatcher) = rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    private fun save() = rule.onNodeWithText("Speichern").performScrollTo()
    private fun tapSave() { val before = asked; save().performClick(); rule.waitUntil(WAIT) { asked > before } }
    private fun closed() = rule.waitUntil(WAIT) { !shown(hasText("Speichern")) }

    private fun killed(total: () -> Int, fill: () -> Unit) {
        val before = total(); fill()
        onTheWay = CountDownLatch(1)
        tapSave(); background()
        onTheWay.countDown(); closed()
        val afterAnswer = synchronized(answers) { total() } - before
        killedAndBack()
        repeat(20) { Thread.sleep(50); rule.waitForIdle() }
        println("AFTER KILL after answer $afterAnswer, after coming back ${synchronized(answers) { total() } - before}, asked $asked, form open ${shown(hasText("Speichern"))}")
        assertEquals(1, synchronized(answers) { total() } - before)
    }
    @Test fun supplierKilled() = killed({ fake.suppliers.size }) { tap("Neuer Lieferant"); type("Name", "TEST Kaffee") }
    @Test fun articleKilled() = killed({ fake.articles.size }) { tap("Artikel"); tap("Neuer Artikel"); type("Bezeichnung", "TEST Kaffee") }
    @Test fun orderKilled() = killed({ fake.orders.size }) { tap("Bestellungen"); tap("Neue Bestellung"); choose("TEST Sägewerk"); scrollTap("Freie Position"); type("Bezeichnung", "TEST Fracht") }
    private fun turn() { background(); killedAndBack() }
    private fun settle() = repeat(20) { Thread.sleep(50); rule.waitForIdle() }
    /** Kontor before 770 knows no keys. Nobody taps twice. */
    @Test fun oldKontorTurned() {
        val before = fake.suppliers.size; keys = false
        tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); onTheWay = CountDownLatch(1); tapSave(); turn(); onTheWay.countDown(); settle()
        println("AFTER KILL old Kontor, turned once, one tap: ${fake.suppliers.size - before} records")
    }
    @Test fun turnedFourTimes() {
        val before = fake.suppliers.size
        tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); onTheWay = CountDownLatch(1); tapSave(); repeat(4) { turn() }; onTheWay.countDown(); closed(); settle()
        assertEquals(1, fake.suppliers.size - before)
    }
    /** Left with „Zurück“ while saving, then the same typed on purpose; also when the first answer comes during the second save. */
    @Test fun leftAndTypedAgain() {
        val before = fake.suppliers.size
        tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); val first = CountDownLatch(1); onTheWay = first; tapSave()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; settle()
        tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); onTheWay = CountDownLatch(0); tapSave(); first.countDown(); closed(); settle()
        println("AFTER KILL left while saving, typed again on purpose: ${fake.suppliers.size - before} records, asked $asked")
    }
    @Test fun refusedAfterTheTurn() {
        val before = fake.suppliers.size; refuse = true
        tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); onTheWay = CountDownLatch(1); tapSave(); turn(); onTheWay.countDown()
        rule.waitUntil(WAIT) { shown(hasText("TEST abgelehnt")) }
        rule.onNode(field("Name")).performScrollTo().assert(hasText("TEST Kaffee"))
        assertEquals(0, fake.suppliers.size - before)
        refuse = false; tapSave(); closed(); settle(); assertEquals(1, fake.suppliers.size - before)
    }
    /** Kept in the background, killed before the answer. */
    @Test fun killedBeforeTheAnswer() {
        val before = fake.suppliers.size; tap("Neuer Lieferant"); type("Name", "TEST Kaffee"); onTheWay = CountDownLatch(1); tapSave(); background(); killedAndBack(); assertEquals("the form is there again", true, shown(hasText("Speichern"))); onTheWay.countDown(); closed()
        assertEquals(1, fake.suppliers.size - before)
    }

    private fun choose(supplier: String) {
        rule.onNodeWithText("Lieferant *").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText(supplier).onLast().performClick(); rule.waitForIdle()
    }

    private companion object { const val WAIT = 90_000L }
}
