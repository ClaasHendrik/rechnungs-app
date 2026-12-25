package de.chc.rechnung.ui.components

import androidx.compose.material3.LocalTextStyle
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

/** How far [FitText] shrinks a text, as a share of its style's size. */
internal const val FIT_TEXT_MIN_SCALE = 0.7f

/**
 * 724: one-line text that shrinks its font (down to [minScale] of the style's size) instead of
 * being cut off. Tester finding on a 360 dp phone with an enlarged display size: „Rechnunger“
 * in the bottom bar, „1 (einma“ in the instalment field. Compose 1.7 has no built-in auto-size.
 * A label of several words that does not fit even then goes over up to three lines (large text: „Rechnung
 * abschließen (Nummer vergeben)“), shrinking further rather than breaking a word, but never below the normal
 * text size. Pass [wrap] = false where the height is fixed.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    minScale: Float = FIT_TEXT_MIN_SCALE,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    wrap: Boolean = true
) {
    val base: TextUnit = if (style.fontSize.isSpecified) style.fontSize else LocalTextStyle.current.fontSize
    var scale by remember(text, base) { mutableStateOf(1f) }
    var ready by remember(text, base) { mutableStateOf(false) }
    var wrapped by remember(text, base) { mutableStateOf(false) }
    val normalSize = minOf(minScale, 1f / androidx.compose.ui.platform.LocalDensity.current.fontScale)
    Text(
        text = text,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        style = if (base.isSpecified) style.copy(fontSize = base * scale) else style,
        textAlign = textAlign ?: if (wrapped) TextAlign.Center else null,
        fontWeight = fontWeight,
        maxLines = if (wrapped) 3 else 1,
        softWrap = wrapped,
        onTextLayout = { r ->
            // Each step only goes one way (smaller, then wrapped), so this settles.
            val shown = r.layoutInput.text.text
            val brokenWord = (0 until r.lineCount - 1).any { line ->
                val end = r.getLineEnd(line)
                end in 1 until shown.length && shown[end - 1].isLetterOrDigit() && shown[end].isLetterOrDigit()
            }
            when {
                wrapped && brokenWord && scale > normalSize -> scale = maxOf(normalSize, scale * 0.9f)
                wrapped || !r.hasVisualOverflow -> ready = true
                scale > minScale -> scale = maxOf(minScale, scale * 0.9f)
                wrap && ' ' in text.trim() -> wrapped = true
                else -> ready = true
            }
        }
    )
}
