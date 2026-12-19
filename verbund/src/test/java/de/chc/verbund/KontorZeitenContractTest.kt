package de.chc.verbund

import de.chc.verbund.KontorZeitenContract as C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One JSON round trip per contract method (Z #38.1). TEST data only. */
@RunWith(RobolectricTestRunner::class)
class KontorZeitenContractTest {
    private val line = C.Line(1, "TEST Arbeitszeit", "2.5", "Std.", "45.00", "STANDARD", 7L)

    @Test fun customers() {
        val c = listOf(C.Customer(1, "K-TEST-1", "TEST Anna", "TEST-Dorf"), C.Customer(2, "", "TEST Bernd", ""))
        assertEquals(c, C.customers(C.customersJson(c)))
    }

    @Test fun productsHourly() {
        val p = listOf(C.Product(7, "TEST Holz spalten", "Std.", "45.00", "STANDARD"))
        assertEquals(p, C.products(C.productsJson(p)))
    }

    @Test fun offersAndOrders() {
        val d = listOf(
            C.Doc(3, "A-TEST-3", 1, "2026-12-01", "ACCEPTED", lines = listOf(line)),
            C.Doc(4, "AU-TEST-4", null, null, "OPEN", true, "Waldweg", "1", "12345", "TEST-Dorf", invoiceId = 9),
        )
        assertEquals(d, C.docs(C.docsJson(d)))
        assertEquals(d[0], C.doc(C.docJson(d[0]).toString()))
        assertNull(C.doc(null))
    }

    @Test fun invoices() {
        val i = listOf(C.Invoice(9, "R-TEST-9", "DRAFT", "2026-12-18", 1), C.Invoice(10, "", "CANCELLED", null, null))
        assertEquals(i, C.invoices(C.invoicesJson(i)))
    }

    @Test fun draftFromProject() {
        val r = C.DraftRequest(5, "TEST Baustelle", 1, "2026-12-01", "2026-12-18", 0, listOf(line), siteCity = "TEST-Dorf", siteAddressEnabled = true)
        assertEquals(r, C.draftRequest(C.draftRequestJson(r)))
        val ok = C.DraftResult(true, 11)
        assertEquals(ok, C.draftResult(C.draftResultJson(ok)))
        val no = C.DraftResult(false, error = "Kunde nicht gefunden.")
        assertEquals(no, C.draftResult(C.draftResultJson(no)))
        assertFalse(C.draftResult(null).ok)
    }

    @Test fun zeitenProjectsAndOpenMinutes() {
        val p = listOf(C.ProjectInfo(5, "TEST Baustelle", 1, 3, null, false))
        assertEquals(p, C.projects(C.projectsJson(p)))
        assertEquals(135, C.openMinutes(C.openMinutesJson(135)))
        assertEquals(0, C.openMinutes("kaputt"))
    }

    @Test fun brokenJsonGivesEmptyLists() {
        assertEquals(emptyList<C.Customer>(), C.customers("{nope"))
        assertEquals(emptyList<C.Doc>(), C.docs(null))
    }

    @Test fun onlyPlainSentencesReachTheUser() {
        assertEquals("Bitte eine Zeit eingeben.", C.calm("Bitte eine Zeit eingeben."))
        assertEquals("Der Kunde ist noch unvollständig. Bitte erst unter „Kunden“ vervollständigen.",
            C.calm("Der Kunde ist noch unvollständig. Bitte erst unter „Kunden“ vervollständigen."))
        for (raw in listOf(null, "", "Failed requirement.", "For input string: \"abc\"", "java.lang.NullPointerException",
                "Value null at id of type org.json.JSONObject\$1 cannot be converted", "SQLiteConstraintException: UNIQUE", "no full stop"))
            assertEquals(raw, C.NOT_SAVED, C.calm(raw))
        assertEquals("Eigener Text.", C.calm("kaputt", "Eigener Text."))
    }
}
