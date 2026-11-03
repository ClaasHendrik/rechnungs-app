package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.CategoryValueType
import java.util.Locale

/**
 * Renders one input per attribute category (dropdown / number / text,
 * depending on [AttributeCategory.valueType]) and reports the edited
 * {categoryId -> AttributeValue} map back via [onValuesChange]. Used by the
 * product editor, and reusable later for a fully free-form invoice line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttributeValuesEditor(
    categories: List<AttributeCategory>,
    optionsByCategory: Map<Long, List<AttributeOption>>,
    values: Map<Long, AttributeValue>,
    onValuesChange: (Map<Long, AttributeValue>) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (category in categories.sortedBy { it.sortOrder }) {
            when (category.valueType) {
                CategoryValueType.SINGLE_SELECT -> {
                    val options = optionsByCategory[category.id].orEmpty()
                    val selectedOptionId = (values[category.id] as? AttributeValue.SelectOption)?.optionId
                    // null entry = "– keine Auswahl –"
                    SelectField(
                        label = category.name,
                        options = listOf<AttributeOption?>(null) + options,
                        selected = options.find { it.id == selectedOptionId },
                        optionLabel = { it?.label ?: "– keine Auswahl –" },
                        onSelect = { option ->
                            onValuesChange(if (option == null) values - category.id else values + (category.id to AttributeValue.SelectOption(option.id)))
                        },
                        placeholder = "–",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CategoryValueType.NUMBER -> {
                    val current = (values[category.id] as? AttributeValue.Number)?.value
                    var text by remember(current) {
                        mutableStateOf(
                            current?.let {
                                if (it == it.toLong().toDouble()) it.toLong().toString() else String.format(Locale.GERMANY, "%.2f", it)
                            } ?: ""
                        )
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { input ->
                            text = input
                            val parsed = input.replace(",", ".").toDoubleOrNull()
                            onValuesChange(
                                if (parsed == null) values - category.id
                                else values + (category.id to AttributeValue.Number(parsed))
                            )
                        },
                        label = { Text(category.name + if (category.unit.isNotBlank()) " (${category.unit})" else "") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CategoryValueType.TEXT -> {
                    val current = (values[category.id] as? AttributeValue.Text)?.value ?: ""
                    OutlinedTextField(
                        value = current,
                        onValueChange = { input ->
                            onValuesChange(
                                if (input.isBlank()) values - category.id
                                else values + (category.id to AttributeValue.Text(input))
                            )
                        },
                        label = { Text(category.name) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
