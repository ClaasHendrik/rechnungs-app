package de.chc.rechnung.zeiten.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Brand (Nordlicht II, Coors · CHC Brand System 3.0, section 06 "Kontor and its modules"):
 * the module "Zeiten" is Purple. Purple is a graphic colour – ticks, bars, charts – never text on Snow.
 * The module icon is the Kontor tile (Midnight, 24 % corners) with a white clock and two ticks, top left and bottom
 * right, in Purple. Proportions follow the app's splash icon (tools/splash/make_splash_icon.py: 512-unit tile,
 * ticks 100 × 30 at 104 from the edge).
 */

/** Module colour "Zeiten" (Purple #B6A7F2). Graphic only. */
val ZeitenPurple = Color(0xFFB6A7F2)
private val Midnight = Color(0xFF101A33)
private val Snow = Color(0xFFF5F6F8)

/** The module tile "Zeiten" – Midnight tile, white clock, Purple corner ticks. */
@Composable
fun ZeitenTile(size: Dp, modifier: Modifier = Modifier, description: String? = null) {
    Canvas(modifier.size(size).let { m -> if (description != null) m.semantics { contentDescription = description } else m }) {
        val u = this.size.width / 512f
        drawRoundRect(Midnight, cornerRadius = CornerRadius(123 * u, 123 * u))
        // Ticks: top left and bottom right.
        drawRect(ZeitenPurple, Offset(104 * u, 104 * u), Size(100 * u, 30 * u))
        drawRect(ZeitenPurple, Offset(104 * u, 104 * u), Size(30 * u, 100 * u))
        drawRect(ZeitenPurple, Offset(308 * u, 378 * u), Size(100 * u, 30 * u))
        drawRect(ZeitenPurple, Offset(378 * u, 308 * u), Size(30 * u, 100 * u))
        // Clock: circle and two hands, as a simple line symbol (stroke like the other module symbols).
        val c = Offset(256 * u, 256 * u)
        val stroke = 19 * u
        drawCircle(Snow, radius = 72 * u, center = c, style = Stroke(stroke))
        drawLine(Snow, c, Offset(c.x, c.y - 44 * u), stroke, StrokeCap.Round)
        drawLine(Snow, c, Offset(c.x + 34 * u, c.y + 20 * u), stroke, StrokeCap.Round)
    }
}

/**
 * Hours recorded against hours planned (offered or ordered): a thin bar with square ends, filled in Purple.
 * Beyond the plan the bar is full and the over-run part is shown in Dusk/Frost (ink-muted), never in a warning colour –
 * more hours are not an error.
 */
@Composable
fun HoursBar(recordedMinutes: Int, plannedHours: Double, modifier: Modifier = Modifier) {
    if (plannedHours <= 0) return
    val planned = plannedHours * 60
    val share = (recordedMinutes / planned).toFloat()
    Box(modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
        if (share <= 1f) Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).fillMaxHeight().background(ZeitenPurple))
        else {
            Box(Modifier.fillMaxWidth().fillMaxHeight().background(MaterialTheme.colorScheme.onSurfaceVariant))
            Box(Modifier.fillMaxWidth(1f / share).fillMaxHeight().background(ZeitenPurple))
        }
    }
}
