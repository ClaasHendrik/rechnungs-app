package de.chc.rechnung.round772

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.MainActivity
import de.chc.rechnung.OpenFileActivity
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Offer
import de.chc.rechnung.onboarding.ErsterStart
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.verbund.OpenRecordActivity
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * A file opened or shared from another app while Kontor is closed, in the background or has unfinished input: „Datei übernehmen“
 * appears, in Kontor's own window. Up to 771 a hidden Kontor took the file and the user saw nothing. TEST data only.
 */
private const val CHOOSER = "Datei übernehmen"

abstract class OpenedFileBase {
    @get:Rule val rule = createMainThreadAndroidComposeRule<ComponentActivity>()
    protected val app get() = ApplicationProvider.getApplicationContext<RechnungApp>()
    protected val uri = Uri.parse("content://com.google.android.apps.docs.storage.legacy/enc=TEST")
    protected val csv = "Name;Straße;PLZ;Ort\r\nTEST Herr Volkmann;Testweg 1;12345;Teststadt\r\n"

    @Before fun prepare() = runBlocking {
        IncomingFiles.uri.value = null; OpenRecordActivity.pending.value = null
        app.settingsRepository.saveConsent(LegalTexts.VERSION)
        ErsterStart.finish(app)
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { csv.toByteArray().inputStream() }
    }

    protected fun opened(u: Uri = uri) = Intent(Intent.ACTION_VIEW).setDataAndType(u, "text/csv").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    protected fun shared() = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    /** The request Kontor's window gets when another app sends [from]. */
    protected fun handedOn(from: Intent): Intent {
        val door = Robolectric.buildActivity(OpenFileActivity::class.java, from.setClass(app, OpenFileActivity::class.java)).create().get()
        assertTrue("the entrance closes at once", door.isFinishing)
        return shadowOf(door).nextStartedActivity
    }
    protected fun kontor(i: Intent = Intent(Intent.ACTION_MAIN)) = Robolectric.buildActivity(MainActivity::class.java, i).setup()
    protected fun ActivityController<MainActivity>.hide() = apply { rule.waitForIdle(); pause(); stop() }
    protected fun ActivityController<MainActivity>.comesBackWith(i: Intent) = apply { restart(); start(); newIntent(i); resume() }
    protected fun count(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes(false).size
    protected fun waitFor(m: SemanticsMatcher) = rule.waitUntil(15_000) { rule.onAllNodes(m).fetchSemanticsNodes(false).isNotEmpty() }
    protected fun chooser() { waitFor(hasText(CHOOSER)); assertEquals("asked once", 1, count(CHOOSER)); assertNull(IncomingFiles.uri.value) }
    protected fun noChooser() { repeat(20) { rule.waitForIdle(); Thread.sleep(50) }; assertEquals(0, count(CHOOSER)) }
    protected fun tap(m: SemanticsMatcher) { waitFor(m); rule.onNode(m).performClick() }

}

abstract class OpenedFile : OpenedFileBase() {
    @Test fun kontorClosed() { val a = kontor(handedOn(opened())); chooser(); a.close() }
    @Test fun sharedWhileClosed() { val a = kontor(handedOn(shared())); chooser(); a.close() }
    @Test fun kontorInTheBackground() { val a = kontor().hide().comesBackWith(handedOn(opened())); chooser(); a.close() }

    @Test fun hiddenSecondWindowDoesNotTakeIt() {
        val hidden = kontor().hide()
        val i = handedOn(shared())
        IncomingFiles.offer(i); noChooser()
        assertEquals("waits for a window the user sees", uri, IncomingFiles.uri.value)
        val seen = kontor(i); chooser()
        seen.close(); hidden.close()
    }

    @Test fun oneFileAfterTheOther() {
        val a = kontor(handedOn(opened())); chooser()
        repeat(2) { tap(hasText("Abbrechen")); rule.waitUntil(5_000) { count(CHOOSER) == 0 }; a.hide().comesBackWith(handedOn(shared())); chooser() }
        a.close()
    }

    @Test fun unfinishedInputStays() {
        val a = kontor()
        tap(hasText("Kunden") and isSelectable()); tap(hasContentDescription("Neuer Kunde"))
        val field = hasText("Notizen") and hasSetTextAction()
        waitFor(field); rule.onNode(field).performScrollTo().performTextInput("TEST noch nicht fertig")
        a.hide().comesBackWith(handedOn(opened())); chooser()
        tap(hasText("Weiter")); waitFor(hasText("Welche Spalte enthält was?", substring = true))
        rule.runOnUiThread { a.get().onBackPressedDispatcher.onBackPressed() }
        waitFor(hasText("TEST noch nicht fertig", substring = true))
        a.close()
    }

    @Test fun offeredAgainWhenAndroidEndedKontorButNotAfterTheAnswer() {
        val i = handedOn(opened())
        val first = kontor(i); chooser()
        val asked = Bundle().also { first.saveInstanceState(it) }; first.close()
        val second = Robolectric.buildActivity(MainActivity::class.java, i).setup(asked); chooser()
        tap(hasText("Abbrechen")); rule.waitUntil(5_000) { count(CHOOSER) == 0 }
        val answered = Bundle().also { second.saveInstanceState(it) }; second.close()
        val third = Robolectric.buildActivity(MainActivity::class.java, i).setup(answered); noChooser(); third.close()
        val overview = kontor(Intent(i).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)); noChooser(); overview.close()
    }

    /** Android ends Kontor before the user has agreed to the terms: the file still waits after that. */
    @Test fun notLostWhenAndroidEndedKontorOnTheConsentPage() {
        runBlocking { app.settingsRepository.saveConsent(0) }
        val i = handedOn(opened())
        val first = kontor(i); noChooser()
        val saved = Bundle().also { first.saveInstanceState(it) }; first.close(); IncomingFiles.uri.value = null
        val second = Robolectric.buildActivity(MainActivity::class.java, i).setup(saved); noChooser()
        runBlocking { app.settingsRepository.saveConsent(LegalTexts.VERSION) }; chooser()
        tap(hasText("Abbrechen")); rule.waitUntil(5_000) { count(CHOOSER) == 0 }
        val answered = Bundle().also { second.saveInstanceState(it) }; second.close()
        val third = Robolectric.buildActivity(MainActivity::class.java, i).setup(answered); noChooser(); third.close()
    }

    @Test fun slowOrUnreadableFilesDoNotReplaceTheOneInTheChooser() {
        val slow = Uri.parse("content://test.slow/TEST-langsam.pdf"); val go = java.util.concurrent.CountDownLatch(1)
        val broken = Uri.parse("content://test.broken/TEST-kaputt.csv")
        shadowOf(app.contentResolver).registerInputStreamSupplier(slow) { go.await(10, java.util.concurrent.TimeUnit.SECONDS); "%PDF-1.4 TEST".toByteArray().inputStream() }
        shadowOf(app.contentResolver).registerInputStreamSupplier(broken) { throw java.io.FileNotFoundException("TEST") }
        val a = kontor(handedOn(opened(slow))); rule.waitUntil(10_000) { IncomingFiles.uri.value == null }
        a.hide().comesBackWith(handedOn(opened())); chooser(); waitFor(hasText("Kontor erkennt eine Tabelle", substring = true))
        go.countDown(); repeat(20) { rule.waitForIdle(); Thread.sleep(50) }
        assertEquals("still the table", 1, rule.onAllNodesWithText("Kontor erkennt eine Tabelle", substring = true).fetchSemanticsNodes(false).size)
        a.hide().comesBackWith(handedOn(opened(broken)))
        rule.waitUntil(10_000) { org.robolectric.shadows.ShadowToast.getTextOfLatestToast()?.startsWith("Die Datei konnte nicht gelesen werden") == true }
        val asked = Bundle().also { a.saveInstanceState(it) }; a.close()
        val again = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup(asked)
        chooser(); waitFor(hasText("Kontor erkennt eine Tabelle", substring = true)); again.close()
    }

    /** The later file takes longer: the first one is shown, and stays if the later one can't be read. */
    @Test fun firstFileStaysIfALaterSlowOneFails() {
        val first = Uri.parse("content://test.slow/TEST-erste.pdf"); val later = Uri.parse("content://test.slow/TEST-zweite.pdf")
        for (readable in listOf(true, false)) {
            val open = List(2) { java.util.concurrent.CountDownLatch(1) }; fun hold(i: Int) = open[i].await(20, java.util.concurrent.TimeUnit.SECONDS)
            shadowOf(app.contentResolver).registerInputStreamSupplier(first) { hold(0); csv.toByteArray().inputStream() }
            shadowOf(app.contentResolver).registerInputStreamSupplier(later) { hold(1); if (readable) "%PDF-1.4 TEST".toByteArray().inputStream() else throw java.io.FileNotFoundException("TEST") }
            val a = kontor(handedOn(opened(first))); rule.waitUntil(10_000) { IncomingFiles.uri.value == null }
            a.hide().comesBackWith(handedOn(opened(later))); rule.waitUntil(10_000) { IncomingFiles.uri.value == null }
            open[0].countDown(); chooser(); val table = hasText("Kontor erkennt eine Tabelle", substring = true); waitFor(table)
            open[1].countDown(); repeat(20) { rule.waitForIdle(); Thread.sleep(50) }
            assertEquals("asked once", 1, count(CHOOSER))
            assertEquals("the later one takes over only if it can be read", if (readable) 0 else 1, rule.onAllNodes(table).fetchSemanticsNodes(false).size)
            a.close(); IncomingFiles.uri.value = null
        }
    }

    @Test fun recordFromASiblingAppOpensInTheWindowTheUserSees() {
        val id = runBlocking {
            val c = app.database.customerDao().upsert(Customer(name = "TEST Kundin"))
            app.database.offerDao().upsert(Offer(customerId = c))
        }
        val hidden = kontor().hide()
        OpenRecordActivity.pending.value = C.KIND_OFFER to id; rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        assertEquals("waits for a window the user sees", C.KIND_OFFER to id, OpenRecordActivity.pending.value)
        val seen = kontor()
        rule.waitUntil(15_000) { OpenRecordActivity.pending.value == null }
        waitFor(hasText("TEST Kundin", substring = true))
        seen.close(); hidden.close()
    }

    /** The page can only be opened once the pages exist; before, Kontor crashed here. */
    @Test fun recordFromASiblingAppWhileKontorStarts() {
        val id = runBlocking { app.database.offerDao().upsert(Offer(customerId = app.database.customerDao().upsert(Customer(name = "TEST Kundin")))) }
        OpenRecordActivity.pending.value = C.KIND_OFFER to id
        val a = kontor(); waitFor(hasText("TEST Kundin", substring = true)); assertNull(OpenRecordActivity.pending.value); a.close()
    }

    /** Kontor's own window, opened as the app symbol opens it: otherwise the next tap on the symbol puts a second Kontor on top. */
    @Test fun handedOnToKontorsOwnWindowWithTheRightToRead() {
        for (from in listOf(opened(), shared())) handedOn(from).let {
            assertEquals(ComponentName(app, MainActivity::class.java), it.component)
            assertTrue(it.filterEquals(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(app, MainActivity::class.java)))
            val own = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION
            assertEquals(own, it.flags and own); assertEquals(0, it.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            assertEquals(uri, it.clipData!!.getItemAt(0).uri); assertEquals(uri, IncomingFiles.fileOf(it))
        }
        assertNull("without a file Kontor just opens", IncomingFiles.fileOf(handedOn(Intent(Intent.ACTION_SEND).setType("text/csv"))))
    }

    @Test fun everyKindOfFileComesInThroughTheEntrance() {
        for (type in listOf("application/pdf", "application/xml", "text/xml", "text/csv", "text/comma-separated-values", "text/tab-separated-values",
            "application/csv", "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            for (i in listOf(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type), Intent(Intent.ACTION_SEND).setType(type)))
                assertEquals("$i", listOf("de.chc.rechnung.OpenFileActivity"),
                    app.packageManager.queryIntentActivities(i.setPackage(app.packageName), 0).map { it.activityInfo.name })
        assertNotEquals("does not hide Kontor from the overview", app.packageName,
            app.packageManager.getActivityInfo(ComponentName(app, OpenFileActivity::class.java), 0).taskAffinity)
    }
}

@RunWith(AndroidJUnit4::class) @Config(sdk = [26], qualifiers = "w360dp-h740dp-xhdpi") class OpenedFileAndroid8Test : OpenedFile()
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi") class OpenedFileAndroid14Test : OpenedFile()

/** On its own: the first setup only runs as long as nothing at all is stored. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class OpenedFileFirstSetupTest : OpenedFileBase() {
    @Test fun fileWaitsForTheEndOfTheFirstSetup() {
        app.getSharedPreferences("erster_start", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val i = handedOn(opened())
        val setup = kontor(i); noChooser(); assertEquals("setup is over it", 0, rule.onAllNodes(hasText("Kunden") and isSelectable()).fetchSemanticsNodes(false).size); assertEquals(uri, IncomingFiles.uri.value); setup.hide().close()
        ErsterStart.finish(app)
        val a = kontor(); chooser(); a.close()
    }
}
