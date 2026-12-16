package de.chc.rechnung.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified

/**
 * 724: one-line text that shrinks its font (down to [minScale] of the style's size) instead of
 * being cut off. Tester finding on a 360 dp phone with an enlarged display size: „Rechnunger“
 * in the bottom bar, „1 (einma“ in the instalment field. Compose 1.7 has no built-in auto-size.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    minScale: Float = 0.7f,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null
) {
    val base: TextUnit = if (style.fontSize.isSpecified) style.fontSize else LocalTextStyle.current.fontSize
    var scale by remember(text, base) { mutableStateOf(1f) }
    var ready by remember(text, base) { mutableStateOf(false) }
    Text(
        text = text,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        style = if (base.isSpecified) style.copy(fontSize = base * scale) else style,
        textAlign = textAlign,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > minScale) scale = maxOf(minScale, scale * 0.9f) else ready = true
        }
    )
}
