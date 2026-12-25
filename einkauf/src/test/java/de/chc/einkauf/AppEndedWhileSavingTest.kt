package de.chc.einkauf

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import de.chc.verbund.KontorEinkaufContract as C

/** When Android ends the app, or which Kontor is there. [total] = records afterwards, [open] = the form is back as typed. */
enum class Moment(val total: Int, val open: Boolean = false, val kontor: Int = 770, val hours: Long = 0) {
    BEFORE_THE_TAP(0, open = true), WHILE_KONTOR_WORKS(1), WHILE_KONTOR_WORKS_HOURS(1, hours = 3), AFTER_THE_ANSWER(1), AFTER_THE_ANSWER_HOURS(1, hours = 3),
    AFTER_THE_PAGE_CLOSED(1), AFTER_THE_ANSWER_TWO_WEEKS(1, open = true, hours = 14 * 24),
    /** An older Kontor knows no keys: nothing is asked again without the user. */
    OLD_KONTOR_WHILE(1, open = true, kontor = 769), OLD_KONTOR_AFTER(1, open = true, kontor = 768),
}

/** One „Speichern“ is one record, also when Android ends the app at any moment of it. TEST data only. */
@RunWith(org.robolectric.ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AppEndedWhileSavingTest(private val form: String, private val moment: Moment) {
    companion object {
        private const val WAIT = 90_000L
        @JvmStatic @org.robolectric.ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun all() = listOf("supplier", "article", "source", "order").flatMap { f -> Moment.entries.map { arrayOf<Any>(f, it) } }
    }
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
    private fun killedAndBack() { registry = null; rule.waitForIdle()
        if (moment.hours > 0) de.chc.rechnung.ui.components.KontorSave.clock = { System.currentTimeMillis() + moment.hours * 3_600_000 }
        registry = androidx.compose.runtime.saveable.SaveableStateRegistry(kept) { true }; rule.waitForIdle() }
    private val fake = FakeEinkaufSource()

    /** Kontor as it is: a key it knows gets the first answer again. */
    private val answers = HashMap<String, String>()
    @Volatile private var asked = 0
    @Volatile private var onTheWay = CountDownLatch(0)
    private fun kontor(method: String, arg: String?, extras: Bundle): Bundle? {
        val json = synchronized(answers) {
            answers.getOrPut(if (moment.kontor >= 770) extras.getString(PendingRequests.EXTRA)!! else java.util.UUID.randomUUID().toString()) {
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
        val answer = Bundle().apply { putString(C.KEY_JSON, json) }
        val wait = onTheWay
        asked++
        wait.await()
        return answer
    }

    @org.junit.After fun clockBack() { de.chc.rechnung.ui.components.KontorSave.clock = System::currentTimeMillis }

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        val pm = shadowOf(app.packageManager)
        val key = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        pm.installPackage(PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key; @Suppress("DEPRECATION") run { versionCode = moment.kontor }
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

    private fun settle() = repeat(20) { Thread.sleep(50); rule.waitForIdle() }
    private fun total() = synchronized(answers) { when (form) { "supplier" -> fake.suppliers.size; "article" -> fake.articles.size
        "source" -> fake.articles.first { it.id == 32L }.sources.size; else -> fake.orders.size } }
    /** From wherever the page is now. */
    private fun fill() = when (form) {
        "supplier" -> { tap("Neuer Lieferant"); type("Name", "TEST Kaffee") }
        "article" -> { if (total() > start) back(); tap("Artikel"); tap("Neuer Artikel"); type("Bezeichnung", "TEST Kaffee") }
        "source" -> { if (total() == start) { tap("Artikel"); tap("TEST Kettenöl") }; scrollTap("Bezugsquelle hinzufügen"); choose("TEST Sägewerk"); type("Einkaufspreis", "12,50") }
        else -> { if (total() > start) back(); tap("Bestellungen"); tap("Neue Bestellung"); choose("TEST Sägewerk"); scrollTap("Freie Position"); type("Bezeichnung", "TEST Fracht") }
    }
    private var start = 0
    private fun back() { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }

    /** Kontor stores at once and answers when [onTheWay] opens; the app's old process hears that answer only if it still lives. */
    @Test fun oneTapIsOneRecord() {
        val before = total(); start = before
        fill()
        if (moment == Moment.BEFORE_THE_TAP) { background(); killedAndBack() }
        else {
            onTheWay = CountDownLatch(1)
            tapSave(); background()
            val after = moment in setOf(Moment.AFTER_THE_ANSWER, Moment.AFTER_THE_ANSWER_HOURS, Moment.AFTER_THE_PAGE_CLOSED, Moment.AFTER_THE_ANSWER_TWO_WEEKS, Moment.OLD_KONTOR_AFTER)
            if (after) { onTheWay.countDown(); closed() }
            if (moment == Moment.AFTER_THE_PAGE_CLOSED) background()
            killedAndBack()
            onTheWay.countDown()
        }
        settle()
        assertEquals("records after one tap", moment.total, total() - before)
        assertEquals("form open", moment.open, shown(hasText("Speichern")))
        if (moment.open) save().assertIsEnabled()
        if (moment == Moment.BEFORE_THE_TAP) { tapSave(); closed(); assertEquals(1, total() - before) }
        if (moment == Moment.AFTER_THE_ANSWER) {
            fill(); tapSave(); closed()
            assertEquals("the same typed again on purpose", 2, total() - before)
        }
    }

    private fun choose(supplier: String) {
        rule.onNodeWithText("Lieferant *").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText(supplier).onLast().performClick(); rule.waitForIdle()
    }
}
