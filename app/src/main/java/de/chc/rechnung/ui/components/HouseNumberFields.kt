package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

/**
 * 768 (Claas, 21.12.2026): the house number gets the number keypad; letters and ranges
 * („12a“, „3-5“) go into a small „Zusatz“ field next to it. Stored as one string as before
 * (no schema change): number + Zusatz, e.g. "12" + "a" = "12a".
 */
object HouseNumber {
    /** "12a" → ("12", "a"); "3-5" → ("3", "-5"); "N6" (no leading digits) → ("", "N6"). */
    fun split(value: String): Pair<String, String> {
        val v = value.trim()
        val digits = v.takeWhile { it.isDigit() }
        return digits to v.removePrefix(digits).trimStart()
    }

    fun join(number: String, extra: String): String {
        val n = number.filter { it.isDigit() }
        val e = extra.trimStart()
        return when {
            e.isEmpty() -> n
            else -> n + e
        }
    }
}

@Composable
fun RowScope.HouseNumberFields(
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean = true,
    isError: Boolean = false,
    /** "Nr. *" in the company data, where * marks what the completeness check asks for. */
    numberLabel: String = "Nr.",
    numberModifier: Modifier = Modifier,
    weightNumber: Float = 0.75f,
    weightExtra: Float = 1f
) {
    val (number, extra) = HouseNumber.split(value)
    OutlinedTextField(
        value = number, onValueChange = { onChange(HouseNumber.join(it, extra)) },
        label = { Text(numberLabel, maxLines = 1, softWrap = false) }, enabled = enabled, isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        selectAllOnFocus = false,
        modifier = numberModifier.weight(weightNumber)
    )
    OutlinedTextField(
        value = extra, onValueChange = { onChange(HouseNumber.join(number, it)) },
        label = { Text("Zusatz", maxLines = 1, softWrap = false) }, enabled = enabled, singleLine = true,
        modifier = Modifier.weight(weightExtra)
    )
}
