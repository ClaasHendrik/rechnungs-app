package de.chc.rechnung.domain

import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import java.util.Locale

/**
 * Turns a {categoryId -> AttributeValue} map into human-readable text, for
 * both the UI (chips on a product/line item) and the printed invoice, where
 * attribute values are folded into the line's description text rather than
 * given their own printed columns (see README for why — keeps the Vordruck
 * template system independent of how many categories exist).
 */
object AttributeFormatter {

    /** One "Holzart: Buche"-style label per selected attribute, in category sortOrder. */
    fun labelledValues(
        values: Map<Long, AttributeValue>,
        categories: List<AttributeCategory>,
        optionsByCategory: Map<Long, List<AttributeOption>>
    ): List<String> {
        return categories.sortedBy { it.sortOrder }.mapNotNull { category ->
            val value = values[category.id] ?: return@mapNotNull null
            val text = formatValue(value, category, optionsByCategory[category.id].orEmpty())
            if (text.isNullOrBlank()) null else "${category.name}: $text"
        }
    }

    /** Just the values, comma-separated, no category names — e.g. "Buche, ofenfertig, 33 cm". */
    fun compactSummary(
        values: Map<Long, AttributeValue>,
        categories: List<AttributeCategory>,
        optionsByCategory: Map<Long, List<AttributeOption>>
    ): String {
        return categories.sortedBy { it.sortOrder }.mapNotNull { category ->
            val value = values[category.id] ?: return@mapNotNull null
            formatValue(value, category, optionsByCategory[category.id].orEmpty())
        }.filter { it.isNotBlank() }.joinToString(", ")
    }

    /**
     * True if every value in [summary] already appears in [description] — e.g. a
     * price-list entry generated from the matrix is *named* "Buche, ofenfertig,
     * Lieferung", so appending the same values again would print them twice.
     */
    fun isCoveredBy(description: String, summary: String): Boolean =
        summary.isBlank() || summary.split(", ").all { description.contains(it.trim(), ignoreCase = true) }

    /** Description plus "(values)" — unless the description already says it all. */
    fun describe(description: String, summary: String): String =
        if (isCoveredBy(description, summary)) description else "$description ($summary)"

    private fun formatValue(value: AttributeValue, category: AttributeCategory, options: List<AttributeOption>): String? =
        when (value) {
            is AttributeValue.SelectOption -> options.find { it.id == value.optionId }?.label
            is AttributeValue.Number -> {
                val numberText = if (value.value == value.value.toLong().toDouble()) {
                    value.value.toLong().toString()
                } else {
                    String.format(Locale.GERMANY, "%.2f", value.value)
                }
                if (category.unit.isNotBlank()) "$numberText ${category.unit}" else numberText
            }
            is AttributeValue.Text -> value.value
        }
}
