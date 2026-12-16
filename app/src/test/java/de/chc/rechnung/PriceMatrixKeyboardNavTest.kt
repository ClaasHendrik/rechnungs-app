package de.chc.rechnung

import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.ui.screens.enterTarget
import de.chc.rechnung.ui.screens.tabTarget
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 0.7 F2: pure navigation math for the price table's keyboard order (spec §4.5/§5.4),
 * checked against a Steven-shaped matrix (2 wood types × 3 qualities × 2 deliveries)
 * without needing a database or Compose test rule.
 */
class PriceMatrixKeyboardNavTest {

    private fun axesOf(woods: Int, qualities: Int, deliveries: Int): PriceMatrix.Axes {
        fun category(name: String) = AttributeCategory(id = 0, name = name, valueType = CategoryValueType.SINGLE_SELECT)
        fun options(n: Int) = (0 until n).map { AttributeOption(id = it.toLong(), categoryId = 0, label = "o$it") }
        val group = PriceMatrixGroup(name = "Test", unitId = 1, axis0CategoryId = 0)
        val unit = UnitEntity(id = 1, label = "Ster", type = UnitType.VOLUME)
        return PriceMatrix.Axes(
            group, unit,
            listOf(
                PriceMatrix.Axis(category("Holzart"), options(woods)),
                PriceMatrix.Axis(category("Qualität"), options(qualities)),
                PriceMatrix.Axis(category("Lieferart"), options(deliveries))
            )
        )
    }

    @Test fun tabMovesRightThenWrapsIntoTheNextRow() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(0, 0, 1), tabTarget(axes, 0, 0, 0, 1))
        assertEquals(Triple(0, 1, 0), tabTarget(axes, 0, 0, 1, 1)) // last delivery column -> next quality row
    }

    @Test fun tabAtTheLastCellOfACardWrapsIntoTheNextCard() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(1, 0, 0), tabTarget(axes, 0, 2, 1, 1)) // last cell of wood 0 -> first cell of wood 1
    }

    @Test fun tabWrapsFromTheVeryLastCellBackToTheVeryFirst() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(0, 0, 0), tabTarget(axes, 1, 2, 1, 1))
    }

    @Test fun shiftTabReversesTab() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(0, 0, 0), tabTarget(axes, 0, 0, 1, -1))
        assertEquals(Triple(0, 2, 1), tabTarget(axes, 1, 0, 0, -1)) // first cell of wood 1 -> last cell of wood 0
    }

    @Test fun enterGoesToTheCellBelowInTheSameColumn() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(0, 1, 1), enterTarget(axes, 0, 0, 1))
    }

    @Test fun enterAtTheLastRowMovesIntoTheNextCardsFirstRow() {
        val axes = axesOf(woods = 2, qualities = 3, deliveries = 2)
        assertEquals(Triple(1, 0, 1), enterTarget(axes, 0, 2, 1))
    }
}
