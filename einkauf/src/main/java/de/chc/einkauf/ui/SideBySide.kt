package de.chc.einkauf.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** What must fit into one side: every word of [text] in one piece ([whole]: all of it on one line), plus [around] for padding; the same for [also]. */
internal class Side(private val text: String, private val style: TextStyle, private val around: Dp = 0.dp, private val whole: Boolean = false, private val also: Side? = null) {
    fun width(measurer: TextMeasurer, density: Density): Int = with(density) {
        (if (whole) listOf(text) else text.split(' ')).maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1, density = density).size.width } + around.roundToPx()
    }.coerceAtLeast(also?.width(measurer, density) ?: 0)
}

/** A form field: its label and the text below it, or a sample of its value that has to be readable as a whole. */
@Composable internal fun fieldSide(label: String, supporting: String? = null) =
    Side(label, MaterialTheme.typography.bodyLarge, 32.dp, also = supporting?.let { Side(it, MaterialTheme.typography.bodySmall, 32.dp) })
@Composable internal fun valueSide(sample: String) = Side(sample, MaterialTheme.typography.bodyLarge, 34.dp, whole = true) // padding and cursor
@Composable internal fun buttonSide(label: String) = Side(label, MaterialTheme.typography.labelLarge, 48.dp)

/**
 * Two children beside each other, shared like [firstWeight] to [secondWeight]; one that needs more takes it from the other.
 * When both do not fit (large text, narrow phone) they stand below each other in full width. Decided by labels and samples,
 * never by what is being typed, so no field jumps. [secondWeight] 0: the second keeps its own width at the end of the row.
 */
@Composable
internal fun SideBySide(
    first: Side, second: Side, firstWeight: Float = 1f, secondWeight: Float = 1f, gap: Dp = 8.dp,
    align: Alignment.Vertical = Alignment.Top, modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    Layout(content, modifier.fillMaxWidth()) { (a, b), constraints ->
        val space = gap.roundToPx()
        val full = constraints.maxWidth
        val room = full - space
        val needA = first.width(measurer, this)
        val needB = second.width(measurer, this)
        val stacked = needA + needB > room
        // Odd pixels go to the first one, as in a Row.
        val shareB = if (secondWeight == 0f) needB else (room * secondWeight / (firstWeight + secondWeight)).roundToInt()
        val widthB = if (secondWeight == 0f) needB else shareB.coerceIn(minOf(needB, room - needA), maxOf(needB, room - needA))
        fun one(width: Int) = Constraints(minWidth = width, maxWidth = width)
        val pa = a.measure(one(if (stacked) full else room - widthB))
        val pb = b.measure(if (stacked && secondWeight == 0f) Constraints(maxWidth = full) else one(if (stacked) full else widthB))
        // Below each other: fields and buttons keep the gap of the row, a text at the end of a row stands close to its line.
        val between = if (secondWeight == 0f) 2.dp.roundToPx() else space
        val height = if (stacked) pa.height + between + pb.height else maxOf(pa.height, pb.height)
        layout(full, height) {
            pa.placeRelative(0, if (stacked) 0 else align.align(pa.height, height))
            pb.placeRelative(if (stacked) 0 else full - widthB, if (stacked) pa.height + between else align.align(pb.height, height))
        }
    }
}
