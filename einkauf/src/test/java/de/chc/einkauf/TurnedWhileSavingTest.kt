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

/** One „Speichern“ is one record, also when the phone is turned before Kontor's answer is there. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TurnedWhileSavingTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val restore = StateRestorationTester(rule)
    private val fake = FakeEinkaufSource()

    /** Kontor as it is: a key it knows gets the first answer again. */
    private val answers = HashMap<String, String>()
    @Volatile private var asked = 0
    @Volatile private var onTheWay = CountDownLatch(0)
    @Volatile private var lost = false
    private fun kontor(method: String, arg: String?, extras: Bundle): Bundle? {
        val json = synchronized(answers) {
            answers.getOrPut(extras.getString(PendingRequests.EXTRA)!!) {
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
        pm.installPackage(PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key; @Suppress("DEPRECATION") run { versionCode = 770 }
            applicationInfo = ApplicationInfo().apply { packageName = "de.chc.rechnung" } })
        val real = KontorEinkaufSource(app) { _, method, arg, extras -> kontor(method, arg, extras) }
        app.source = object : EinkaufSource by fake {
            override suspend fun saveSupplier(s: C.Supplier) = real.saveSupplier(s)
            override suspend fun saveArticle(a: C.ArticleUse) = real.saveArticle(a)
            override suspend fun saveSource(s: C.Source) = real.saveSource(s)
            override suspend fun saveOrder(o: C.Order) = real.saveOrder(o)
        }
        app.kontor = { KontorState.CONNECTED }
        restore.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }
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

    /** Fills a new form, turns the phone while saving, and does the same once more on purpose. */
    private fun oneRecordPerSave(back: Boolean, total: () -> Int, fill: () -> Unit) {
        val before = total()
        fill()
        onTheWay = CountDownLatch(1)
        tapSave()
        restore.emulateSavedInstanceStateRestore(); rule.waitForIdle()
        save().assertIsNotEnabled() // nothing to change or save again in what is stored already
        onTheWay.countDown()
        closed()
        assertEquals("turned while saving", before + 1, synchronized(answers) { total() })
        if (back) { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
        fill(); tapSave(); closed()
        assertEquals("the same typed again on purpose", before + 2, synchronized(answers) { total() })
    }

    @Test fun supplier() = oneRecordPerSave(back = false, { fake.suppliers.size }) {
        tap("Neuer Lieferant"); type("Name", "TEST Kaffeerösterei")
    }

    @Test fun article() = oneRecordPerSave(back = true, { fake.articles.size }) {
        tap("Artikel"); tap("Neuer Artikel"); type("Bezeichnung", "TEST Kaffee")
    }

    @Test fun source() {
        tap("Artikel"); tap("TEST Kettenöl")
        oneRecordPerSave(back = false, { fake.articles.first { it.id == 32L }.sources.size }) {
            scrollTap("Bezugsquelle hinzufügen"); choose("TEST Sägewerk"); type("Einkaufspreis", "12,50")
        }
    }

    @Test fun order() = oneRecordPerSave(back = true, { fake.orders.size }) {
        tap("Bestellungen"); tap("Neue Bestellung"); choose("TEST Sägewerk"); scrollTap("Freie Position"); type("Bezeichnung", "TEST Fracht")
    }

    private fun choose(supplier: String) {
        rule.onNodeWithText("Lieferant *").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText(supplier).onLast().performClick(); rule.waitForIdle()
    }

    @Test fun answerLostAfterTheTurnGivesTheFormBack() {
        val before = fake.suppliers.size
        tap("Neuer Lieferant"); type("Name", "TEST Kaffeerösterei")
        onTheWay = CountDownLatch(1); lost = true
        tapSave()
        restore.emulateSavedInstanceStateRestore(); rule.waitForIdle()
        onTheWay.countDown()
        rule.waitUntil(WAIT) { shown(hasText("Speichern") and isEnabled()) }
        rule.onNode(field("Name")).performScrollTo().assert(hasText("TEST Kaffeerösterei"))
        lost = false
        tapSave(); closed()
        assertEquals("stored the first time, only the answer was lost", before + 1, fake.suppliers.size)
    }

    private companion object { const val WAIT = 90_000L }
}
