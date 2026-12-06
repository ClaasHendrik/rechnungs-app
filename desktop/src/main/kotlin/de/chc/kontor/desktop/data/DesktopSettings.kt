package de.chc.kontor.desktop.data

import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.domain.Address
import org.json.JSONObject

/**
 * The tablet settings the desktop needs, read from the backup's `settings.json`
 * (format of `BusinessSettingsRepository.exportRaw`: `{ key: { "t": type, "v": value } }`).
 *
 * Port of the key names and defaults in app/…/data/BusinessSettings.kt (`settingsFlow`, `datevFlow`) –
 * that file needs Android's DataStore and cannot be shared as-is. Keys are a contract the main
 * session logs in docs/decisions-log.md; unknown keys are ignored.
 */
data class DesktopSettings(
    val businessName: String = "",
    val ownerName: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Deutschland",
    val email: String = "",
    val phone: String = "",
    val taxNumber: String = "",
    val vatId: String = "",
    val iban: String = "",
    val bic: String = "",
    val bankName: String = "",
    val isKleinunternehmer: Boolean = true,
    val numberSeriesCode: String = "",
    val nextInvoiceSequence: Int = 1,
    val numberSequenceYear: Int = 0,
    val showLimitProjection: Boolean = false,
    val datev: DatevSettings = DatevSettings(),
    /** Tablet: Optionen → App → Schrift = "Besonders gut lesbar" (key `ui_font`, value `LEGIBLE`). */
    val legibleFont: Boolean = false,
) {
    /** "Hauptgerät" / "Zweitgerät B" – the same words as the tablet's "Dieses Gerät" setting. */
    val deviceLabel: String get() = if (numberSeriesCode.isEmpty() || numberSeriesCode == "A") "Hauptgerät" else "Zweitgerät $numberSeriesCode"

    val streetLine: String get() = Address.streetLine(street, houseNumber)

    companion object {
        fun parse(json: String): DesktopSettings {
            val o = runCatching { JSONObject(json) }.getOrElse { JSONObject() }
            fun v(key: String): Any? = o.optJSONObject(key)?.opt("v")?.takeIf { it != JSONObject.NULL }
            fun s(key: String) = v(key)?.toString()
            fun b(key: String) = v(key) as? Boolean
            fun i(key: String) = (v(key) as? Number)?.toInt()
            // Same fallback as settingsFlow: before 0.6.1 the house number was part of the street.
            val (street, houseNumber) = s("houseNumber")?.let { (s("street") ?: "") to it } ?: Address.split(s("street") ?: "")
            val datevMap = o.keys().asSequence().filter { it.startsWith("datev_") }
                .mapNotNull { k -> s(k)?.let { k.removePrefix("datev_") to it } }.toMap()
            return DesktopSettings(
                businessName = s("businessName") ?: "",
                ownerName = s("ownerName") ?: "",
                street = street,
                houseNumber = houseNumber,
                postalCode = s("postalCode") ?: "",
                city = s("city") ?: "",
                country = s("country") ?: "Deutschland",
                email = s("email") ?: "",
                phone = s("phone") ?: "",
                taxNumber = s("taxNumber") ?: "",
                vatId = s("vatId") ?: "",
                iban = s("iban") ?: "",
                bic = s("bic") ?: "",
                bankName = s("bankName") ?: "",
                isKleinunternehmer = b("isKleinunternehmer") ?: true,
                numberSeriesCode = s("numberSeriesCode") ?: "",
                nextInvoiceSequence = i("nextInvoiceSequence") ?: 1,
                numberSequenceYear = i("numberSequenceYear") ?: 0,
                showLimitProjection = b("showLimitProjection") ?: false,
                datev = DatevSettings.fromMap(datevMap),
                legibleFont = s("ui_font") == "LEGIBLE",
            )
        }
    }
}
