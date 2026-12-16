package de.chc.rechnung.domain

import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceHintsTest {
    private fun p(name: String, price: Double) = Product(name = name, unit = "pauschal", defaultUnitPriceNet = price, defaultTaxRate = TaxRateType.REDUCED)

    @Test fun missingPrice() {
        assertTrue(PriceHints.missingPrice(p("Lieferung bis 25 km", 0.0)))
        assertFalse(PriceHints.missingPrice(p("Lieferung bis 10 km (frei)", 0.0)))
        assertFalse(PriceHints.missingPrice(p("Beratung kostenlos", 0.0)))
        assertFalse(PriceHints.missingPrice(p("Lieferung bis 25 km", 25.0)))
        assertTrue(PriceHints.missingPrice(p("Freiburger Brett", 0.0)))
    }

    @Test fun services() {
        assertTrue(PriceHints.looksLikeService("Lieferung 20 km"))
        assertTrue(PriceHints.looksLikeService("Anfahrtspauschale"))
        assertFalse(PriceHints.looksLikeService("Buche, ofenfertig 33 cm"))
    }
}
