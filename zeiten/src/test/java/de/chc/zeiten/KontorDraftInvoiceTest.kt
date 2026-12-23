package de.chc.zeiten

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** M #51.4: [KontorDraftInvoice] – Kontor makes the draft; a missing or refusing Kontor becomes one calm sentence. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontorDraftInvoiceTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val project = Project(id = 7, name = "TEST Altbau", customerId = 3)
    private val lines = listOf(InvoiceLineItem(invoiceId = 0, position = 1, description = "TEST Arbeit", quantity = 2.5, unit = "Std.",
        unitPriceNet = 48.0, taxRateType = TaxRateType.STANDARD))
    private val day = LocalDate.of(2026, 12, 20)
    private val original = KontorData.call

    @After fun restore() { KontorData.call = original }

    private fun create() = runBlocking { KontorDraftInvoice(ctx).create(project, 3, lines, day, day, 1, listOf(11, 12)) }

    private fun locked(): String = try { create(); fail("expected Zeiten.Locked"); "" } catch (e: Zeiten.Locked) { e.message.orEmpty() }

    @Test fun kontorMakesTheDraftWithTheHours() {
        var sent: JSONObject? = null
        KontorData.call = { _, method, arg, _ ->
            assertEquals(C.DRAFT_FROM_PROJECT, method)
            sent = JSONObject(arg!!)
            C.bundle(C.draftResultJson(C.DraftResult(true, invoiceId = 42)))
        }
        assertEquals(42L, create())
        val req = sent!!.toString()
        assertTrue(req, req.contains("TEST Altbau") && req.contains("2.5") && req.contains("11") && req.contains("12"))
    }

    @Test fun noKontorIsACalmSentence() {
        KontorData.call = { _, _, _, _ -> null }
        assertTrue(locked().startsWith("Kontor ist nicht erreichbar."))
    }

    @Test fun aRefusalKeepsKontorsReasonWhenItIsReadable() {
        KontorData.call = { _, _, _, _ -> C.bundle(C.draftResultJson(C.DraftResult(false, error = "Der Kunde ist in Kontor gelöscht."))) }
        assertEquals("Der Kunde ist in Kontor gelöscht.", locked())
    }

    @Test fun aTechnicalRefusalBecomesTheFallback() {
        KontorData.call = { _, _, _, _ -> C.bundle(C.draftResultJson(C.DraftResult(false, error = "java.lang.IllegalStateException: x"))) }
        assertEquals("Kontor konnte den Entwurf nicht anlegen. Bitte versuchen Sie es noch einmal.", locked())
    }

    @Test fun aCrashInTheCallIsTreatedLikeNoKontor() {
        KontorData.call = { _, _, _, _ -> error("Binder weg") }
        assertTrue(locked().startsWith("Kontor ist nicht erreichbar."))
    }
}
