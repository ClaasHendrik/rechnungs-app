/* One test per class: the app keeps its database per process (forkEvery = 1 gives each class a fresh one). TEST data only. */
package de.chc.rechnung.round770

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingPayments
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.belege.bank.BankImportCard
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankImport.Parsed
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Only a payment added by hand can be removed, and the next import does not bring it back. */
@RunWith(AndroidJUnit4::class)
class BankRemoveAddedTest : BankReviewBase() {
    @Test fun removedAndImportedAgain(): Unit = runBlocking {
        val files = listOf(
            "CAMT" to Parsed(day, -10.0, "TEST Jonas", "", "Lohn", "TEST-R"),   // the bank gives a reference
            "CAMT" to Parsed(day, -20.0, "TEST Jonas", "", "Lohn"),             // it gives none
            "CSV" to Parsed(day, 30.0, "TEST Maria", "", "Brennholz"),
        )
        for ((format, p) in files) {
            BankImport.store(app, listOf(p), format)
            val imported = dao.getAll().single { it.amount == p.amount }
            val added = BankImport.addAnyway(app, p, format)!!
            assertEquals(added, dao.getById(added.id))
            assertTrue(added.addedByHand); assertFalse(imported.addedByHand)

            assertNotNull("an imported payment stays", BankImport.remove(app, imported))
            assertEquals(0, dao.deleteAdded(imported.id))
            assertNull(BankImport.remove(app, added))
            assertNull("a second tap is no error", BankImport.remove(app, added))
            assertEquals(listOf(imported), dao.getAll().filter { it.amount == p.amount })

            val again = BankImport.store(app, listOf(p), format)
            assertEquals(BankImport.Result(0, 1, format), again); assertEquals(listOf(p), again.known)

            // „Rückgängig“: the very same line; then it counts as a payment of its own again.
            BankImport.putBack(app, added)
            assertEquals(added, dao.getById(added.id))
            assertEquals(2, BankImport.store(app, listOf(p, p.copy(copy = 1)), format).skipped)
            assertTrue("already there", runCatching { BankImport.putBack(app, added) }.isFailure)
        }
    }
}

/** A matched or booked payment stays; the reason is said. The same through the Belege app's call. */
@RunWith(AndroidJUnit4::class)
class BankRemoveMatchedTest : BankReviewBase() {
    @Test fun firstReleaseTheMatch(): Unit = runBlocking {
        fun remote(id: Long) = JSONObject(KontorBelegeHandlers.call(app, KontorBelegeContract.DAO,
            JSONObject().put("op", KontorBelegeContract.BANK_DELETE_ADDED).put("id", id).toString(), null)!!.getString(KontorBelegeContract.KEY_JSON)!!)
        val p = Parsed(day, -50.0, "TEST Birkenweg", "", "Beleg 1")
        BankImport.store(app, listOf(p), "CAMT")
        val added = BankImport.addAnyway(app, p, "CAMT")!!
        val receipt = app.database.expenseDao().upsert(Expense(date = day, supplier = "TEST Birkenweg", gross = 50.0, paidWith = PaidWith.CARD.name))
        val links = OutgoingPayments.link(app, added.id, listOf(OutgoingPayments.Share(Kind.EXPENSE, receipt, 5000)))

        assertEquals("Diese Zahlung ist zugeordnet. Bitte tippen Sie zuerst unter „Ausgaben aus dem Kontoauszug“ auf „Zuordnung lösen“.", BankImport.remove(app, added))
        assertEquals("Diese Zahlung ist zugeordnet. Bitte tippen Sie zuerst in Kontor unter „Ausgaben aus dem Kontoauszug“ auf „Zuordnung lösen“.", remote(added.id).getString("error"))
        assertEquals(1, app.database.outgoingDao().links().size); assertNotNull(dao.getById(added.id))

        OutgoingPayments.unlink(app, links)
        assertFalse(remote(added.id).has("error"))
        assertNull(dao.getById(added.id))
        assertNotNull(app.database.expenseDao().getById(receipt))

        // „Ohne Beleg erledigt“ is no match: it can go, and comes back with its status.
        val done = BankImport.addAnyway(app, p, "CAMT")!!
        OutgoingPayments.finishWithoutDocument(app, done.id)
        val before = dao.getById(done.id)!!
        assertNull(BankImport.remove(app, before)); BankImport.putBack(app, before)
        assertEquals("IGNORED", dao.getById(done.id)!!.status)

        val booked = BankLine(bookingDate = day, amount = 9.0, dedupeKey = "TEST-9", source = "CSV" + BankLine.BY_HAND, status = "BOOKED", invoiceId = 1)
        val id = dao.insert(booked)
        assertEquals("Diese Zahlung ist auf eine Rechnung gebucht und bleibt deshalb hier.", BankImport.remove(app, booked.copy(id = id)))
        assertEquals(0, dao.deleteAdded(id))
    }
}

/** After a restore the app still knows which payments were added by hand. */
@RunWith(AndroidJUnit4::class)
class BankAddedBackupTest : BankReviewBase() {
    @Test fun theMarkIsInTheBackup(): Unit = runBlocking {
        val p = Parsed(day, 30.0, "TEST Maria", "", "Brennholz")
        BankImport.store(app, listOf(p), "CSV")
        val added = BankImport.addAnyway(app, p, "CSV")!!
        val backup = BackupService.collect(app)
        assertNull(BankImport.remove(app, added))
        BackupService.restore(app, backup)
        assertEquals(listOf(added), dao.added())
        assertNull(BankImport.remove(app, added))
        assertEquals(1, dao.getAll().size)
    }
}

/** The page: question, removed, „Rückgängig“; and „Rückgängig“ right after adding. */
abstract class BankRemoveAddedWalk(private val prefix: String) : GuideHarness() {
    /** [shot] draws the page below a dialog; this draws the dialog. */
    private fun top(name: String) {
        compose.waitForIdle()
        val root = compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().last().root
        val view = (root as androidx.compose.ui.platform.ViewRootForTest).view.rootView
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        java.io.File("build/guide-shots").mkdirs()
        java.io.File("build/guide-shots/$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun removeOne() {
        seedBase()
        val p = Parsed(LocalDate.now(), 100.0, "TEST Maria", "", "Brennholz")
        val out = Parsed(LocalDate.now(), -50.0, "TEST Birkenweg", "", "Beleg 1")
        val r = runBlocking {
            BankImport.store(app, listOf(p, out), "CSV")
            val matched = BankImport.addAnyway(app, out, "CSV")!!
            val receipt = app.database.expenseDao().upsert(Expense(date = LocalDate.now(), supplier = "TEST Birkenweg", gross = 50.0, paidWith = PaidWith.CARD.name))
            OutgoingPayments.link(app, matched.id, listOf(OutgoingPayments.Share(Kind.EXPENSE, receipt, 5000)))
            BankImport.store(app, listOf(p), "CSV")
        }
        fun count() = runBlocking { app.database.bankLineDao().getAll().size }
        fun until(n: Int) = compose.waitUntil(UI_TIMEOUT_MS) { count() == n }
        val page = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { RechnungTheme { if (page.value) BankImportCard() else BankLinesReview(onClose = {}, imported = r) } }

        fun add() { waitForText("Trotzdem hinzufügen"); scrollTo(text("Trotzdem hinzufügen")); tap(text("Trotzdem hinzufügen")); until(4) }
        waitForText("Schon vorhanden (1)", substring = true)
        scrollTo(text("Schon vorhanden (1)", substring = true)); tap(text("Schon vorhanden (1)", substring = true))
        add(); waitForText("Rückgängig"); tap(text("Rückgängig")); until(3)
        add()

        compose.runOnUiThread { page.value = true }
        waitForText("Selbst hinzugefügte Zahlungen (2)")
        shot("${prefix}M2_10_kontoauszuege")
        tap(text("Selbst hinzugefügte Zahlungen (2)"))
        waitForText("TEST Maria"); waitForText("TEST Birkenweg")
        shot("${prefix}M2_11_selbst_hinzugefuegt")
        fun remove(name: String) = compose.onAllNodes(hasText("Entfernen"))[if (name == "TEST Maria") 0 else 1]
        remove("TEST Birkenweg").let { scrollTo(it); tap(it) }
        waitForText("Diese Zahlung ist zugeordnet.", substring = true)
        shot("${prefix}M2_12_zugeordnet")
        assertEquals(4, count())
        remove("TEST Maria").let { scrollTo(it); tap(it) }
        waitForText("Zahlung entfernen?")
        top("${prefix}M2_13_frage")
        tap(compose.onAllNodes(hasText("Entfernen")).let { it[it.fetchSemanticsNodes().size - 1] }); until(3)
        waitForText("Zahlung entfernt")
        shot("${prefix}M2_14_entfernt")
        tap(text("Rückgängig")); until(4)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class BankRemoveAddedPhoneTest : BankRemoveAddedWalk("phone__")

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE, fontScale = 1.5f)
class BankRemoveAddedLargeFontTest : BankRemoveAddedWalk("gross__")
