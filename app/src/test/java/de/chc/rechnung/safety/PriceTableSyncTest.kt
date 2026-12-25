package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.PriceTables
import de.chc.rechnung.domain.UnitSeeds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The automatic sync of the price tables runs while a table is created or deleted. */
@RunWith(AndroidJUnit4::class)
class PriceTableSyncTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val rounds = 40

    private suspend fun kind(name: String): Long {
        val id = PriceTables.newCategory(db, name).id
        (1..6).forEach { db.attributeOptionDao().upsert(AttributeOption(categoryId = id, label = "$name $it", sortOrder = it)) }
        return id
    }

    private suspend fun table(name: String, kind: Long): PriceMatrixGroup {
        UnitSeeds.ensureSeeded(db)
        return PriceTables.create(db, name, db.unitDao().findByLabel("Stück")!!.id, TaxRateType.REDUCED, listOf(kind))
    }

    @Test fun aNewTableNeverWaitsForever(): Unit = runBlocking {
        val first = kind("TEST A"); val second = kind("TEST B"); table("TEST eins", first)
        var hung = 0
        repeat(rounds) { round ->
            db.productDao().getAll().forEach { db.productDao().delete(it) } // so that the sync has something to write
            val done = withTimeoutOrNull(3000) {
                val sync = async(Dispatchers.IO) { PriceMatrix.syncAll(db) }
                delay(round % 8L)
                table("TEST zwei", second); sync.await()
            }
            if (done == null) hung++
            else assertEquals("both tables are complete", 12, db.productDao().getAll().size)
            db.priceMatrixGroupDao().findByName("TEST zwei")?.let { PriceTables.delete(db, it) }
        }
        assertEquals("of $rounds rounds stuck", 0, hung)
    }

    @Test fun aDeletedTableLeavesNoEntries(): Unit = runBlocking {
        val kind = kind("TEST C"); var left = 0
        repeat(rounds) { round ->
            val table = table("TEST drei", kind)
            db.productDao().getAll().forEach { db.productDao().delete(it) }
            val sync = async(Dispatchers.IO) { PriceMatrix.syncAll(db) }
            delay(round % 8L)
            PriceTables.delete(db, table); sync.await()
            val rest = db.productDao().getAll(); if (rest.isNotEmpty()) left++
            rest.forEach { db.productDao().delete(it) }
        }
        assertEquals("of $rounds rounds with entries of a deleted table", 0, left)
    }

    /** The table was read before it was deleted. */
    @Test fun aTableReadEarlierAndDeletedSinceGetsNoEntries(): Unit = runBlocking {
        val table = table("TEST vier", kind("TEST D"))
        PriceTables.delete(db, table); PriceMatrix.sync(db, table)
        assertEquals(0, db.productDao().getAll().size)
    }
}
