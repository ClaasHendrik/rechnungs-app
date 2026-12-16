package de.chc.rechnung.domain

import de.chc.rechnung.data.Product

/**
 * 0.8.1 (Claas): small nudges so that services (delivery, travel, ...) end up in the catalogue
 * with a real price, like the goods themselves.
 */
object PriceHints {
    /** 0,00 € and not deliberately free ("Lieferung bis 10 km (frei)", "kostenlos", "gratis"). */
    fun missingPrice(product: Product): Boolean =
        product.defaultUnitPriceNet == 0.0 && !deliberatelyFree(product.name)

    fun deliberatelyFree(name: String): Boolean =
        Regex("""\bfrei\b|kostenlos|gratis|inklusive|inkl\.""", RegexOption.IGNORE_CASE).containsMatchIn(name)

    private val serviceWords = listOf("lieferung", "anfahrt", "fahrt", "transport", "versand", "porto", "aufbau", "montage",
        "entsorgung", "arbeitszeit", "arbeitsstunde", "stunde", "pauschale", "zuschlag", "pfand", "miete", "leihgebühr")

    /** A free line that looks like a recurring service ("Lieferung 20 km", "Anfahrt") – worth saving as an Artikel. */
    fun looksLikeService(description: String): Boolean {
        val d = description.lowercase()
        return serviceWords.any { d.contains(it) }
    }
}
