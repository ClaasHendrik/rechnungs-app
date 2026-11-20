package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.ProductDuplication
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 0.7 F3: duplicating a matrix product drops its matrix axis values so the copy is a free "Weitere Position", not a second cell of the same combination. */
@RunWith(AndroidJUnit4::class)
class ProductDuplicationDropsMatrixAxesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun duplicatingAMatrixProductStripsItsAxisValues() = runBlocking {
        GuideSeed.base(app)
        val product = app.database.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Abholung") }

        val stripped = ProductDuplication.freeStandingAttributeValues(app.database, product)

        assertTrue(AttributeJson.decode(product.attributeValuesJson).isNotEmpty())
        assertTrue(stripped.isEmpty())
    }
}

/** A product that isn't part of any price-matrix group (e.g. "Anfahrt") keeps whatever attribute values it has when duplicated. */
@RunWith(AndroidJUnit4::class)
class ProductDuplicationKeepsNonMatrixValuesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun duplicatingAFreePositionKeepsItsAttributeValues() = runBlocking {
        GuideSeed.base(app)
        val lengthCategoryId = app.database.attributeCategoryDao().getAll().first { it.name == "Stücklänge" }.id
        val freePosition = Product(
            name = "Anfahrt", unit = "pauschal", defaultUnitPriceNet = 20.0,
            attributeValuesJson = AttributeJson.encode(mapOf(lengthCategoryId to AttributeValue.Number(33.0)))
        )
        app.database.productDao().upsert(freePosition)
        val saved = app.database.productDao().observeAll().first().first { it.name == "Anfahrt" }

        val kept = ProductDuplication.freeStandingAttributeValues(app.database, saved)

        assertFalse(kept.isEmpty())
        assertEquals(AttributeValue.Number(33.0), kept[lengthCategoryId])
    }
}
