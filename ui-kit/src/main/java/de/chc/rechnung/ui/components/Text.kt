package de.chc.rechnung.ui.components

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale

/*
 * 752 (style gap audit A2/A5/A6, Claas via M #27): CAPS in the optional styles without changing any string.
 * Drop-in for Material's Text (same name and parameters, imported by the screens). Inside a [ProvideCaps] block – button
 * labels, chip labels, the top-bar title, set by the shared components for the styles that ask for it – the text is
 * drawn in capitals; screen readers and tests still get the normal spelling (semantics keep the original text).
 * Everywhere else it is exactly Material's Text.
 */

/** True inside a part that the current style draws in capitals. */
val LocalTextCaps = compositionLocalOf { false }

/** Draws the [content]'s texts in capitals when [caps] is on („Besonders gut lesbar“ switches it off). */
@Composable
fun ProvideCaps(caps: Boolean, content: @Composable () -> Unit) {
    val legible = androidx.compose.material3.MaterialTheme.typography.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible
    if (!caps || legible) content() else CompositionLocalProvider(LocalTextCaps provides true, content = content)
}

/** 757: a text in the style's own heading font (not with „Besonders gut lesbar“). */
@Composable
private fun isHeadingFont(family: FontFamily?): Boolean {
    if (family == null) return false
    val t = androidx.compose.material3.MaterialTheme.typography
    if (t.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible) return false
    return family == t.headlineSmall.fontFamily && family != t.bodyLarge.fontFamily
}

/** 753 (A7): a text in the style's heading font while the style draws headings in capitals. */
@Composable
private fun headingCaps(family: FontFamily?): Boolean {
    if (family == null || !de.chc.rechnung.ui.theme.LocalStyleSpec.current.headingCaps) return false
    val t = androidx.compose.material3.MaterialTheme.typography
    if (t.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible) return false
    return family == t.headlineSmall.fontFamily && family != t.bodyLarge.fontFamily
}

private fun Modifier.keepSpelling(original: String) = this.clearAndSetSemantics { text = AnnotatedString(original) }

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    val caps = LocalTextCaps.current || headingCaps(fontFamily ?: style.fontFamily)
    // 757 (A7): gradient letters on headings (style heading font), only where the look defines one (Anstoß dark).
    val brush = LocalTextBrush.current
        ?: de.chc.rechnung.ui.theme.LocalLookExtras.current.headingBrush?.takeIf {
            // Headings only: large text in the heading font (buttons in the same font keep their colour).
            val size = if (fontSize.isSp) fontSize else style.fontSize
            isHeadingFont(fontFamily ?: style.fontFamily) && size.isSp && size.value >= 20f
        }
    val m = if (caps) modifier.keepSpelling(text) else modifier
    if (brush != null && color == Color.Unspecified) {
        // Material's Text would turn the brush back into a colour, so the gradient goes through BasicText.
        androidx.compose.foundation.text.BasicText(
            if (caps) text.uppercase(Locale.GERMANY) else text, m,
            style.merge(TextStyle(fontSize = fontSize, fontWeight = fontWeight, fontStyle = fontStyle, fontFamily = fontFamily,
                letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign ?: androidx.compose.ui.text.style.TextAlign.Unspecified,
                lineHeight = lineHeight)).copy(brush = brush),
            onTextLayout, overflow, softWrap, maxLines, minLines
        )
        return
    }
    androidx.compose.material3.Text(
        if (caps) text.uppercase(Locale.GERMANY) else text,
        m,
        color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
        overflow, softWrap, maxLines, minLines, onTextLayout, style
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    // Styled texts (links, bold parts) keep their spans; capitals only for plain labels.
    androidx.compose.material3.Text(
        text, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
        lineHeight, overflow, softWrap, maxLines, minLines, inlineContent, onTextLayout, style
    )
}
