package de.chc.rechnung.round723

import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.BulkPriceChange
import de.chc.rechnung.domain.BulkPriceChange.Mode
import de.chc.rechnung.domain.BulkPriceChange.Scope
import de.chc.rechnung.domain.CatalogGroups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/** F12 / F2 (0.9.10): bulk price change maths and Warengruppe helpers. */
class BulkPriceChangeTest {
    private val buche = Product(id = 1, name = "TEST Buche", defaultUnitPriceNet = 100.0, defaultTaxRate = TaxRateType.REDUCED)
    private val anz = Product(id = 2, name = "TEST Anzünder", defaultUnitPriceNet = 2.0, catalogGroup = "Anzünden & Briketts")
    private val frei = Product(id = 3, name = "Lieferung bis 10 km (frei)", defaultUnitPriceNet = 0.0, defaultTaxRate = TaxRateType.REDUCED, catalogGroup = "Lieferung")
    private val zone = Product(id = 4, name = "Lieferung bis 25 km", defaultUnitPriceNet = 20.0, defaultTaxRate = TaxRateType.REDUCED, catalogGroup = "lieferung ")
    private val all = listOf(buche, anz, frei, zone)
    private val tableOf = mapOf(1L to 9L)

    @Test fun percentForKleinunternehmerOnNet() {
        val c = BulkPriceChange.compute(listOf(buche), Mode.PERCENT, BigDecimal("5"), kleinunternehmer = true).single()
        assertEquals(BigDecimal("105.00"), c.newShown)
        assertEquals(105.0, c.newNet, 0.0)
    }

    @Test fun amountForVatPayerOnGross() {
        // 100 net at 7 % = 107,00 gross; + 2,50 € = 109,50 gross -> 102,3364 net
        val c = BulkPriceChange.compute(listOf(buche), Mode.AMOUNT, BigDecimal("2.50"), kleinunternehmer = false).single()
        assertEquals(BigDecimal("107.00"), c.oldShown)
        assertEquals(BigDecimal("109.50"), c.newShown)
        assertEquals(102.3364, c.newNet, 0.00001)
    }

    @Test fun zeroAndNegativeResultsAreSkipped() {
        val changes = BulkPriceChange.compute(listOf(frei, anz), Mode.AMOUNT, BigDecimal("-3"), kleinunternehmer = true)
        assertTrue(changes.all { it.skipped })
        assertFalse(changes.any { it.changes })
        assertEquals(2.0, changes.first { it.product.id == 2L }.newNet, 0.0)
    }

    @Test fun scopes() {
        assertEquals(listOf(1L), BulkPriceChange.select(all, Scope.Table(9, "Brennholz"), tableOf).map { it.id })
        // Case and spaces do not split a group; table cells are never part of a Warengruppe scope.
        assertEquals(listOf(3L, 4L), BulkPriceChange.select(all, Scope.Group("Lieferung"), tableOf).map { it.id })
        assertEquals(emptyList<Long>(), BulkPriceChange.select(all, Scope.NoGroup, tableOf).map { it.id })
        assertEquals(4, BulkPriceChange.select(all, Scope.All, tableOf).size)
    }

    @Test fun groupHelpers() {
        assertEquals(listOf("Lieferung", "Anzünden & Briketts"), CatalogGroups.inUse(all))
        assertEquals(listOf("Lieferung", "Anzünden & Briketts", "Dienstleistung"), CatalogGroups.suggestions(all))
        val sections = CatalogGroups.sections(listOf(buche, anz, zone))
        assertEquals(listOf("Anzünden & Briketts", "lieferung", ""), sections.map { it.first })
    }
}
