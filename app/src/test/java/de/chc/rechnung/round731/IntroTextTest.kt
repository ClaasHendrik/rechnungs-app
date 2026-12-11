/* 731: intro text per invoice with placeholders (D4), units „Monat“/„Einsatz“. TEST data only. One concern per class. */
package de.chc.rechnung.round731

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.domain.TextPlaceholders
import de.chc.rechnung.domain.UnitSeeds
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private suspend fun customer(): Long {
    GuideSeed.base(app)
    return GuideSeed.addCustomer(app, Customer(customerNumber = "10731", name = "TEST Objekt Muster", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
}

class TextPlaceholdersTest {
    private val c = TextPlaceholders.Context(LocalDate.of(2027, 6, 3), LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 31), 14)

    @Test fun fillsKnownAndListsUnknown() {
        assertEquals(
            "Reinigung im Mai 2027 (01.05.2027 bis 31.05.2027), Rechnung vom 03.06.2027, zahlbar in 14 Tagen, Objekt {Objekt}",
            TextPlaceholders.fill("Reinigung im {Monat} ({von} bis {bis}), Rechnung vom {Rechnungsdatum}, zahlbar in {Tage} Tagen, Objekt {Objekt}", c)
        )
        assertEquals(listOf("{Objekt}", "{Datum}"), TextPlaceholders.unfilled("{Monat} {Objekt} {Datum} {Objekt}"))
        assertEquals("01.05.2027", TextPlaceholders.fill("{Leistungsdatum}", c))
        // Single day: {bis} = {von}; no service date: the invoice date.
        assertEquals("03.06.2027–03.06.2027", TextPlaceholders.fill("{von}–{bis}", c.copy(performanceDate = null, performanceEndDate = null)))
        assertEquals("kein {Platzhalter", TextPlaceholders.fill("kein {Platzhalter", c))
    }
}

/** An invoice with "{Objekt}" left in the text cannot be issued; once replaced it can, and the text is then frozen. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class IntroTextFinalizeTest {
    @Test fun blocksUnfilledThenFreezes(): Unit = runBlocking {
        IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST".toByteArray(), false) }
        val draft = GuideSeed.draft(app, customer())
        val dao = app.database.invoiceDao()
        dao.upsert(dao.getById(draft)!!.copy(introText = "Pflege für das Objekt {Objekt} im {Monat}:", performanceDate = LocalDate.of(2027, 5, 1)))
        try { app.invoiceRepository.finalize(draft, LocalDate.of(2027, 6, 1)); fail("must refuse") }
        catch (e: IllegalStateException) { assertTrue(e.message, e.message!!.contains("{Objekt}")) }

        dao.upsert(dao.getById(draft)!!.copy(introText = "Pflege für das Objekt Lindenweg 8 im {Monat}:"))
        val issued = app.invoiceRepository.finalize(draft, LocalDate.of(2027, 6, 1))
        val (_, data) = InvoiceRenderDataLoader.load(app, issued.id)!!
        assertEquals("Pflege für das Objekt Lindenweg 8 im Mai 2027:", InvoicePdfRenderer.introTextFor(data))
        try {
            app.database.openHelper.writableDatabase.execSQL("UPDATE invoices SET introText = 'x' WHERE id = ${issued.id}")
            fail("introText must be frozen")
        } catch (e: Exception) {
            assertTrue(generateSequence<Throwable>(e) { it.cause }.any { it.message.orEmpty().contains("GoBD") })
        }
    }
}

/** No own text: the default from the settings is used (and its placeholders filled). */
@RunWith(AndroidJUnit4::class)
class IntroTextDefaultTest {
    @Test fun defaultText(): Unit = runBlocking {
        val draft = GuideSeed.draft(app, customer())
        val s = app.settingsRepository
        s.save(s.settingsFlow.first().copy(introText = "Lieferung vom {Leistungsdatum}:"))
        val dao = app.database.invoiceDao()
        dao.upsert(dao.getById(draft)!!.copy(performanceDate = LocalDate.of(2027, 2, 9)))
        val (_, data) = InvoiceRenderDataLoader.load(app, draft)!!
        assertNull(data.introText)
        assertEquals("Lieferung vom 09.02.2027:", InvoicePdfRenderer.introTextFor(data))
        s.save(s.settingsFlow.first().copy(introText = ""))
        assertNull(InvoicePdfRenderer.introTextFor(InvoiceRenderDataLoader.load(app, draft)!!.second))
    }
}

/** A recurring invoice carries its intro text; {Monat} is filled per period. */
@RunWith(AndroidJUnit4::class)
class IntroTextRecurringTest {
    @Test fun perPeriod(): Unit = runBlocking {
        val source = GuideSeed.draft(app, customer())
        val dao = app.database.invoiceDao()
        dao.upsert(dao.getById(source)!!.copy(introText = "Hausmeisterdienst Lindenweg 8 im {Monat}:"))
        val id = RecurringInvoices.createFromInvoice(app, source, "TEST Hausmeister", RecurringInterval.MONTHLY, LocalDate.of(2027, 1, 1), RecurringInvoice.ALL_MONTHS, null)
        assertEquals("Hausmeisterdienst Lindenweg 8 im {Monat}:", app.database.recurringInvoiceDao().getById(id)!!.introText)
        val drafts = RecurringInvoices.createDue(app, LocalDate.of(2027, 3, 5))
        val texts = drafts.map { InvoicePdfRenderer.introTextFor(InvoiceRenderDataLoader.load(app, it)!!.second) }
        assertEquals(listOf("Hausmeisterdienst Lindenweg 8 im Januar 2027:", "Hausmeisterdienst Lindenweg 8 im Februar 2027:"), texts)
    }
}

/** Existing installs get „Monat“ and „Einsatz“ once; a unit the user deleted afterwards does not come back. */
@RunWith(AndroidJUnit4::class)
class NewUnitsTest {
    @Test fun addedOnce(): Unit = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        // Simulate an install from before 731.
        val sql = db.openHelper.writableDatabase
        sql.execSQL("DELETE FROM units WHERE label IN ('Monat', 'Einsatz')")
        UnitSeeds.addNewDefaults(db, app.settingsRepository)
        assertNotNull(db.unitDao().findByLabel("Monat")); assertNotNull(db.unitDao().findByLabel("Einsatz"))
        sql.execSQL("DELETE FROM units WHERE label = 'Einsatz'")
        UnitSeeds.addNewDefaults(db, app.settingsRepository)
        assertNull("deleted by the user, stays deleted", db.unitDao().findByLabel("Einsatz"))
    }
}
