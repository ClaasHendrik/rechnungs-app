package de.chc.rechnung.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Drop-in replacement for Material 3's OutlinedTextField (same parameters),
 * imported explicitly by the screens. Keyboard behaviour for the tablet with
 * a hardware keyboard (beta session 31.10.):
 *
 * - **Fields are single-line by default** (D30): Enter, Tab and ↓ go to the
 *   next field, Shift+Tab and ↑ to the previous one. A line break that the
 *   on-screen/hardware keyboard sends as text is removed and also moves on.
 * - `maxLines > 1` (e.g. the customer name, up to 3 lines): the text wraps;
 *   Enter still moves on, Shift+Enter adds a line break.
 * - `minLines > 1` (notes, closing text): Enter adds a new line,
 *   Ctrl+Enter / Tab move on.
 * - **Number fields select their content on entry** (D33), so typing "2"
 *   replaces the default "1" (keyboard type Number/Decimal, or
 *   [selectAllOnFocus] = true).
 *
 * Focus order follows the layout (top to bottom, left to right).
 */
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    @Suppress("UNUSED_PARAMETER") singleLine: Boolean = true,
    maxLines: Int = 1,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    selectAllOnFocus: Boolean = keyboardOptions.keyboardType == KeyboardType.Decimal || keyboardOptions.keyboardType == KeyboardType.Number
) {
    val focus = LocalFocusManager.current
    val multiLine = minLines > 1
    val wrapped = !multiLine && maxLines > 1
    val single = !multiLine && !wrapped
    var options = if (!multiLine && keyboardOptions.imeAction == ImeAction.Default) keyboardOptions.copy(imeAction = ImeAction.Next) else keyboardOptions
    // 768 (Claas): text starts with a capital letter unless a field says otherwise (names ask for Words);
    // e-mail fields never get auto-correction (no extra space after a dot).
    val textLike = options.keyboardType == KeyboardType.Text || options.keyboardType == KeyboardType.Unspecified
    if (textLike && options.capitalization == KeyboardCapitalization.Unspecified) options = options.copy(capitalization = KeyboardCapitalization.Sentences)
    if (options.keyboardType == KeyboardType.Email) options = options.copy(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None)

    // Local TextFieldValue so the selection can be controlled (select-all on entry);
    // the text itself always follows [value].
    var local by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (local.text == value) local else TextFieldValue(value, TextRange(value.length))
    var selectAllPending by remember { mutableStateOf(false) }
    var allowLineBreak by remember { mutableStateOf(false) }
    var wasFocused by remember { mutableStateOf(false) }

    androidx.compose.material3.OutlinedTextField(
        value = shown,
        onValueChange = { incoming ->
            var next = incoming
            var moveOn = false
            val added = incoming.text.count { it == '\n' } - shown.text.count { it == '\n' }
            if (!multiLine && added > 0 && !(wrapped && allowLineBreak)) {
                // Enter arrived as text (keyboards differ): drop the new line break and go to the next field.
                next = TextFieldValue(shown.text, shown.selection)
                moveOn = true
            }
            allowLineBreak = false
            if (selectAllPending && next.text == shown.text && !moveOn) {
                // First tap after entering the field would place the cursor: keep everything selected once.
                next = next.copy(selection = TextRange(0, next.text.length))
                selectAllPending = false
            } else if (next.text != shown.text) {
                selectAllPending = false
            }
            local = next
            if (next.text != value) onValueChange(next.text)
            if (moveOn) focus.moveFocus(FocusDirection.Next)
        },
        modifier = modifier
            .onFocusChanged { state ->
                if (state.isFocused && !wasFocused && selectAllOnFocus && !readOnly) {
                    local = shown.copy(selection = TextRange(0, shown.text.length))
                    selectAllPending = true
                }
                wasFocused = state.isFocused
            }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                when {
                    e.key == Key.Tab -> { focus.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next); true }
                    enter && wrapped && e.isShiftPressed -> { allowLineBreak = true; false }
                    enter && !multiLine -> { focus.moveFocus(FocusDirection.Next); true }
                    enter && multiLine && e.isCtrlPressed -> { focus.moveFocus(FocusDirection.Next); true }
                    !multiLine && e.key == Key.DirectionDown -> { focus.moveFocus(FocusDirection.Next); true }
                    !multiLine && e.key == Key.DirectionUp -> { focus.moveFocus(FocusDirection.Previous); true }
                    else -> false
                }
            },
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = options,
        keyboardActions = keyboardActions,
        singleLine = single,
        maxLines = if (single) 1 else if (multiLine) Int.MAX_VALUE else maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
        // 747 (full style look): the style's input shape and outline colour, unless the caller set its own.
        shape = if (shape === OutlinedTextFieldDefaults.shape) de.chc.rechnung.ui.theme.LocalStyleSpec.current.inputShape ?: shape else shape,
        colors = de.chc.rechnung.ui.theme.LocalLookExtras.current.outlineColor?.let { c -> if (colors == OutlinedTextFieldDefaults.colors()) OutlinedTextFieldDefaults.colors(unfocusedBorderColor = c) else null } ?: colors
    )
}
