package de.chc.rechnung.round767

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.verbund.KontorEinkaufHandlers as H
import de.chc.verbund.KontorEinkaufContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Z 20.12.: the Einkauf supplier carries the optional IBAN; an older Einkauf app (no field) never wipes it. TEST data only. */
@RunWith(AndroidJUnit4::class)
class EinkaufSupplierIbanTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun call(method: String, arg: String) = C.json(H.call(app, method, arg, null))

    @Test fun ibanIsSavedNormalisedAndKeptWhenNotSent() = runBlocking {
        val a = C.answer(call(C.SAVE_SUPPLIER, C.supplierJson(C.Supplier(0, name = "TEST Sägewerk Ibs", iban = "de89 3704 0044 0532 0130 00"))), C::supplier)
        assertTrue(a.error, a.ok)
        val s = a.value!!
        assertEquals("DE89370400440532013000", s.iban)
        assertEquals("DE89370400440532013000", app.database.customerDao().getById(s.id)!!.iban)
        // Sent without the field (older Einkauf app): JSON has no "iban" → Kontor keeps it.
        val json = org.json.JSONObject(C.supplierJson(s.copy(name = "TEST Sägewerk Ibs GmbH"))).apply { remove("iban") }.toString()
        assertEquals(null, C.supplier(json)!!.iban)
        assertTrue(C.answer(call(C.SAVE_SUPPLIER, json), C::supplier).ok)
        assertEquals("DE89370400440532013000", app.database.customerDao().getById(s.id)!!.iban)
    }
}
