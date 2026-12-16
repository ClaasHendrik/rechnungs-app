/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.PriceTables
import de.chc.rechnung.domain.UnitSeeds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A non-firewood business: a bakery table Sorte × Größe, a one-characteristic table, the one-table rule, delete. */
@RunWith(AndroidJUnit4::class)
class PriceTablesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun createUseDelete() = runBlocking {
        val db = app.database
        UnitSeeds.ensureSeeded(db)
        val stueck = db.unitDao().findByLabel("Stück")!!
        val sorte = PriceTables.newCategory(db, "Sorte")
        val groesse = PriceTables.newCategory(db, "Größe")
        val farbe = PriceTables.newCategory(db, "Farbe")
        listOf("Roggen", "Dinkel").forEachIndexed { i, l -> db.attributeOptionDao().upsert(AttributeOption(categoryId = sorte.id, label = l, sortOrder = i)) }
        listOf("500 g", "1 kg", "1,5 kg").forEachIndexed { i, l -> db.attributeOptionDao().upsert(AttributeOption(categoryId = groesse.id, label = l, sortOrder = i)) }
        listOf("weiß", "rot").forEachIndexed { i, l -> db.attributeOptionDao().upsert(AttributeOption(categoryId = farbe.id, label = l, sortOrder = i)) }

        val brot = PriceTables.create(db, "Brot", stueck.id, TaxRateType.REDUCED, listOf(sorte.id, groesse.id))
        val kerzen = PriceTables.create(db, "Kerzen", stueck.id, TaxRateType.STANDARD, listOf(farbe.id))
        val products = db.productDao().observeAll().first()
        assertEquals(6 + 2, products.size)
        assertTrue(products.any { it.name == "Dinkel · 1 kg" && it.defaultTaxRate == TaxRateType.REDUCED })
        assertTrue(products.any { it.name == "rot" })

        // A characteristic belongs to one table only.
        val err = runCatching { PriceTables.create(db, "Brot 2", stueck.id, TaxRateType.REDUCED, listOf(sorte.id)) }.exceptionOrNull()
        assertTrue(err is PriceTables.Problem)

        // Editing keeps prices, changes tax on the entries.
        val one = db.productDao().observeAll().first().first { it.name == "Roggen · 500 g" }
        db.productDao().upsert(one.copy(defaultUnitPriceNet = 3.5))
        PriceTables.update(db, brot, "Brot & Brötchen", stueck.id, TaxRateType.STANDARD)
        val after = db.productDao().observeAll().first().first { it.name == "Roggen · 500 g" }
        assertEquals(3.5, after.defaultUnitPriceNet, 0.001); assertEquals(TaxRateType.STANDARD, after.defaultTaxRate)

        // Syncing all tables creates nothing new; deleting a table removes only its entries.
        PriceMatrix.syncAll(db)
        assertEquals(8, db.productDao().observeAll().first().size)
        PriceTables.delete(db, kerzen)
        assertEquals(6, db.productDao().observeAll().first().size)
        assertEquals(1, db.priceMatrixGroupDao().getAll().size)
    }
}
