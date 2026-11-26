package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.AttributeUsage
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** M5-adjacent bug fix (found answering the KAL team's questionnaire, 23.11.2026): a product's
 * or invoice line's attribute value is a JSON reference, not a real foreign key, so deleting a
 * category/option it points at used to silently orphan it. These check that usage is actually
 * counted before the UI lets a delete through. */
@RunWith(AndroidJUnit4::class)
class AttributeUsageCountsReferencingProductsTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun forOptionAndForCategoryCountTheSeededBrennholzProducts() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val holzart = db.attributeCategoryDao().getAll().first { it.name == "Holzart" }
        val buche = db.attributeOptionDao().getForCategory(holzart.id).first { it.label == "Buche" }

        // Every seeded product has a Holzart; some (5 wood types) are specifically "Buche".
        val buyCount = AttributeUsage.forOption(db, holzart.id, buche.id)
        assertTrue("expected at least one Buche product, got ${buyCount.products}", buyCount.products > 0)

        val categoryCount = AttributeUsage.forCategory(db, holzart.id)
        assertTrue("category count must be >= one option's count", categoryCount.products >= buyCount.products)

        // An option from a category nothing references should count zero.
        val unused = db.attributeOptionDao().upsert(de.chc.rechnung.data.AttributeOption(categoryId = holzart.id, label = "TEST Unbenutzt"))
        val unusedOption = db.attributeOptionDao().getForCategory(holzart.id).first { it.id == unused }
        assertEquals(0, AttributeUsage.forOption(db, holzart.id, unusedOption.id).total)
    }
}

/** A category that's an axis of an existing price-matrix group is correctly identified as
 * blocking a delete (ON DELETE RESTRICT) - this is what the category-delete dialog checks
 * before even attempting the delete, instead of letting it crash. */
@RunWith(AndroidJUnit4::class)
class AttributeUsageFindsBlockingMatrixGroupsTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun groupsUsingFindsTheBrennholzGroupForEachOfItsThreeAxes() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val group = db.priceMatrixGroupDao().getAll().first { it.name == "Brennholz" }
        val allGroups = db.priceMatrixGroupDao().getAll()

        for (axisCategoryId in listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId)) {
            val blocking = AttributeUsage.groupsUsing(allGroups, axisCategoryId)
            assertTrue("expected the Brennholz group to block deleting axis category $axisCategoryId", blocking.any { it.id == group.id })
        }

        // A freshly created, unused category blocks nothing.
        val freeCategoryId = db.attributeCategoryDao().upsert(
            de.chc.rechnung.data.AttributeCategory(name = "TEST Unbenutzt", sortOrder = db.attributeCategoryDao().nextSortOrder())
        )
        assertEquals(emptyList<Any>(), AttributeUsage.groupsUsing(allGroups, freeCategoryId))
    }
}
