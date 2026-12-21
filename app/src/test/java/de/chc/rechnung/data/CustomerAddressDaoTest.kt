package de.chc.rechnung.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Schema 43 DAO: extra addresses and the background log. TEST data only. */
@RunWith(AndroidJUnit4::class)
class CustomerAddressDaoTest {
    @Test fun addressesAndLog() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.customerAddressDao()
        val a = db.customerDao().upsert(Customer(name = "TEST Kunde A", iban = "DE89370400440532013000"))
        val b = db.customerDao().upsert(Customer(name = "TEST Kunde B", mainIsDelivery = false))
        val nord = dao.upsertAddress(CustomerAddress(customerId = a, label = "TEST Lager Nord", street = "TEST Weg", postalCode = "12345", city = "TEST Ort"))
        dao.upsertAddress(CustomerAddress(customerId = a, label = "TEST Büro", isDelivery = false))
        dao.upsertAddress(CustomerAddress(customerId = b, label = "TEST Baustelle"))
        assertEquals(listOf("TEST Lager Nord", "TEST Büro"), dao.addresses(a).map { it.label })
        assertEquals(3, dao.allAddresses().size)
        dao.upsertAddress(dao.addresses(a).first().copy(city = "TEST Neustadt"))
        assertEquals("TEST Neustadt", dao.addresses(a).first { it.id == nord }.city)
        dao.deleteAddress(nord)
        assertEquals(listOf("TEST Büro"), dao.addresses(a).map { it.label })
        dao.addLog(CustomerAddressLog(customerId = a, changedAt = 2, oldAddress = "TEST alt 2", newAddress = "TEST neu 2", source = "SWAP"))
        dao.addLog(CustomerAddressLog(customerId = a, changedAt = 1, oldAddress = "TEST alt 1", newAddress = "TEST neu 1", source = "EDIT"))
        assertEquals(listOf("EDIT", "SWAP"), dao.logOf(a).map { it.source })
        assertEquals("DE89370400440532013000", db.customerDao().getById(a)!!.iban)
        assertEquals(false, db.customerDao().getById(b)!!.mainIsDelivery)
        db.close()
    }
}
