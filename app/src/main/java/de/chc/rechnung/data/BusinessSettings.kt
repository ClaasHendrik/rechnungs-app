package de.chc.rechnung.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by checkedPreferences("business_settings",
    de.chc.rechnung.ui.components.DamagedFiles.SETTINGS_RESTORED, de.chc.rechnung.ui.components.DamagedFiles.SETTINGS_LOST)

/**
 * The business's own master data: who is issuing the invoice, whether the
 * §19 UStG Kleinunternehmer rule applies, and the invoice-numbering scheme.
 * Stored as simple key/value Preferences (DataStore) since it is always a
 * single row, unlike customers/products/invoices which live in Room.
 */
data class BusinessSettings(
    val businessName: String = "",
    val ownerName: String = "",
    val street: String = "",
    /** Own house number (separate field since 0.6.1). */
    val houseNumber: String = "",
    /** 0.9.5: the own address has no house number (confirmed by the user). */
    val noHouseNumber: Boolean = false,
    val postalCode: String = "",
    val city: String = "",
    /** 722: „Meine Eingabe ist richtig“ for the own address (see [de.chc.rechnung.domain.PostalDirectory.confirmationKey]). */
    val postalConfirmed: String = "",
    val country: String = "Deutschland",
    val email: String = "",
    val phone: String = "",
    val taxNumber: String = "",
    val vatId: String = "",
    val iban: String = "",
    val bic: String = "",
    val bankName: String = "",
    val isKleinunternehmer: Boolean = true,
    val defaultPaymentTermsDays: Int = 14,
    /** Default Zahlungsziel of a new invoice (0.7.1). */
    val defaultPaymentTerms: PaymentTerms = PaymentTerms.DAYS,
    /**
     * 0.7.1: prices are entered including VAT by default ("Brutto"); off = entered plus VAT ("Netto").
     * Only matters without the Kleinunternehmer rule. Stored prices stay net either way.
     */
    val pricesIncludeVat: Boolean = true,
    /** 0.9.0: finalized invoices leave the device as ZUGFeRD e-invoices (PDF with embedded XML). */
    val eInvoice: Boolean = true,
    /** 733: show „Art der Rechnung“ (Abschlags-/Schlussrechnung) in the invoice editor. Off by default; an industry
     *  package may switch it on. */
    val advanceInvoices: Boolean = false,
    /** 734 (D6): new invoices use „Endpreise (brutto)“ – the gross amount per line is kept exactly. Off by default. */
    val endPrices: Boolean = false,
    /** 734 (C13): federal state of the business ("HE", "BY" …; "" = not set → only nationwide holidays). */
    val federalState: String = "",
    /** 734: Bavaria – 15 August is a holiday here (true in most Bavarian towns). */
    val holidayMariaeHimmelfahrt: Boolean = true,
    /** 734: Bavaria – the business is in the city of Augsburg (Hohes Friedensfest, 8 August). */
    val holidayAugsburg: Boolean = false,
    /** 734: Saxony/Thuringia – Fronleichnam is a holiday in the business's town. */
    val holidayFronleichnamLocal: Boolean = false,
    /** 734: due dates of recurring invoices skip the holidays of the customer's federal state (if stored) instead. */
    val holidaysByCustomer: Boolean = false,
    /** 0.7.2: show the crude year-end projection under the Kleinunternehmer limit. */
    val showLimitProjection: Boolean = false,
    /**
     * 0.7.2: screen the app opens on - "HOME" (default) or "INVOICES". Not offered in the
     * options yet (planned before roll-out); screenshot tests set INVOICES.
     */
    val landingPage: String = "HOME",
    /** Legacy (≤ 0.5.0): free prefix. No longer used for new numbers, kept so old backups still load. */
    val invoiceNumberPrefix: String = "",
    /**
     * Floor for the next running number in [numberSequenceYear] (YYYY-NNN scheme).
     * In another year the series starts at 1. The actual next number is never
     * below highest-issued-number-of-the-year + 1 (see InvoiceRepository.finalize).
     */
    val nextInvoiceSequence: Int = 1,
    /** Legacy (≤ 0.5.0) digit count; the YYYY-NNN scheme always uses at least 3 digits. */
    val invoiceNumberDigits: Int = 4,
    /** Year that [nextInvoiceSequence] refers to; 0 = not set yet. */
    val numberSequenceYear: Int = 0,
    // --- Texts used by the form layout (Formular-Layout, modelled on the paper invoice) ---
    /** Label printed in front of the phone number, e.g. "Tel./WhatsApp". */
    val phoneLabel: String = "Tel.",
    /** Optional extra line in the letterhead, e.g. opening hours. */
    val headerExtraLine: String = "",
    /** Account holder printed with the bank details (if different from the business name). */
    val accountHolder: String = "",
    val introText: String = DEFAULT_INTRO_TEXT,
    val closingText: String = DEFAULT_CLOSING_TEXT,
    /** Bottom-right line on the invoice, e.g. for signing on delivery. Empty = not printed. */
    val confirmationText: String = DEFAULT_CONFIRMATION_TEXT,
    /** Number series of THIS device: "" on the main device (2027-001), "B", "C" … on further devices (2027-B-001). */
    val numberSeriesCode: String = "",
    /** Number formats (JSON of [de.chc.rechnung.domain.NumberFormat]; "" = default). See domain/NumberFormats.kt. */
    val invoiceNumberFormat: String = "",
    val offerNumberFormat: String = "",
    val deliveryNoteNumberFormat: String = "",
    /** Angebote: default "gültig bis" distance in days, and default intro/closing text of a new offer. */
    val offerValidityDays: Int = DEFAULT_OFFER_VALIDITY_DAYS,
    val offerIntroText: String = DEFAULT_OFFER_INTRO_TEXT,
    val offerClosingText: String = DEFAULT_OFFER_CLOSING_TEXT,
    /** 773: the settings were lost and „Firmendaten & Steuer“ has not been saved since (see CheckedPreferences). */
    val toConfirm: Boolean = false
) {
    /** 773: nothing is numbered with settings the user has not seen. Every path that gives a document a number asks first. */
    fun requireConfirmed() {
        if (toConfirm) throw de.chc.rechnung.ui.components.Refusal(CONFIRM_FIRST)
    }

    /** "Waldweg 1" for printing. */
    val streetLine: String get() = de.chc.rechnung.domain.Address.streetLine(street, houseNumber)

    companion object {
        const val CONFIRM_FIRST = "Ihre Einstellungen waren beschädigt: Bitte prüfen und speichern Sie zuerst „Mehr → Firmendaten & Steuer“."
        const val DEFAULT_INTRO_TEXT = "Für geliefertes Holz berechne ich Ihnen wie folgt:"
        const val DEFAULT_CLOSING_TEXT = "Danke für Ihren Auftrag.\nWir hoffen, Sie auch weiterhin als Kunden begrüßen zu dürfen."
        const val DEFAULT_CONFIRMATION_TEXT = "Betrag erhalten. / Lieferung erhalten."
        const val DEFAULT_OFFER_VALIDITY_DAYS = 30
        const val DEFAULT_OFFER_INTRO_TEXT = "Vielen Dank für Ihre Anfrage. Gerne biete ich Ihnen Folgendes an:"
        /** Default up to 0.9.10 (object missing, tester 09.12.2026); a stored copy of it reads as the new default. */
        const val OLD_OFFER_INTRO_TEXT = "Vielen Dank für Ihre Anfrage. Gerne biete ich Ihnen an:"
        const val DEFAULT_OFFER_CLOSING_TEXT = "Dieses Angebot ist unverbindlich und bis zum angegebenen Datum gültig.\nÜber Ihren Auftrag würde ich mich freuen."
    }

    /**
     * Counter floor for [year]: the stored value if it belongs to that year, otherwise 1. With an invoice format
     * that counts on across years, the stored value always applies.
     */
    fun sequenceFloorFor(year: Int): Int = when {
        !de.chc.rechnung.domain.NumberFormats.invoice(this).restartsYearly -> nextInvoiceSequence.coerceAtLeast(1)
        numberSequenceYear == year -> nextInvoiceSequence.coerceAtLeast(1)
        else -> 1
    }

    /** The next invoice number as it will most likely be issued (e.g. "2027-001"), without consuming it. */
    fun previewNextInvoiceNumber(year: Int = java.time.LocalDate.now().year): String =
        de.chc.rechnung.domain.NumberFormats.invoice(this).format(year, sequenceFloorFor(year), numberSeriesCode)

    /** The legally required note for the invoice footer, if any. */
    fun kleinunternehmerNote(): String? =
        if (isKleinunternehmer) "Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet." else null
}

class BusinessSettingsRepository(private val context: Context) {

    private object Keys {
        val businessName = stringPreferencesKey("businessName")
        val ownerName = stringPreferencesKey("ownerName")
        val street = stringPreferencesKey("street")
        val houseNumber = stringPreferencesKey("houseNumber")
        val noHouseNumber = booleanPreferencesKey("noHouseNumber")
        val numberSeriesCode = stringPreferencesKey("numberSeriesCode")
        val invoiceNumberFormat = stringPreferencesKey("invoiceNumberFormat")
        val offerNumberFormat = stringPreferencesKey("offerNumberFormat")
        val deliveryNoteNumberFormat = stringPreferencesKey("deliveryNoteNumberFormat")
        val postalCode = stringPreferencesKey("postalCode")
        val city = stringPreferencesKey("city")
        val postalConfirmed = stringPreferencesKey("postalConfirmed")
        val country = stringPreferencesKey("country")
        val email = stringPreferencesKey("email")
        val phone = stringPreferencesKey("phone")
        val taxNumber = stringPreferencesKey("taxNumber")
        val vatId = stringPreferencesKey("vatId")
        val iban = stringPreferencesKey("iban")
        val bic = stringPreferencesKey("bic")
        val bankName = stringPreferencesKey("bankName")
        val isKleinunternehmer = booleanPreferencesKey("isKleinunternehmer")
        val defaultPaymentTermsDays = intPreferencesKey("defaultPaymentTermsDays")
        val defaultPaymentTerms = stringPreferencesKey("defaultPaymentTerms")
        val pricesIncludeVat = booleanPreferencesKey("pricesIncludeVat")
        val eInvoice = booleanPreferencesKey("eInvoice")
        val advanceInvoices = booleanPreferencesKey("advanceInvoices")
        val endPrices = booleanPreferencesKey("endPrices")
        val federalState = stringPreferencesKey("federalState")
        val holidayMariaeHimmelfahrt = booleanPreferencesKey("holidayMariaeHimmelfahrt")
        val holidayAugsburg = booleanPreferencesKey("holidayAugsburg")
        val holidayFronleichnamLocal = booleanPreferencesKey("holidayFronleichnamLocal")
        val holidaysByCustomer = booleanPreferencesKey("holidaysByCustomer")
        val showLimitProjection = booleanPreferencesKey("showLimitProjection")
        val landingPage = stringPreferencesKey("landingPage")
        val invoiceNumberPrefix = stringPreferencesKey("invoiceNumberPrefix")
        val nextInvoiceSequence = intPreferencesKey("nextInvoiceSequence")
        val invoiceNumberDigits = intPreferencesKey("invoiceNumberDigits")
        val numberSequenceYear = intPreferencesKey("numberSequenceYear")
        val phoneLabel = stringPreferencesKey("phoneLabel")
        val headerExtraLine = stringPreferencesKey("headerExtraLine")
        val accountHolder = stringPreferencesKey("accountHolder")
        val introText = stringPreferencesKey("introText")
        val closingText = stringPreferencesKey("closingText")
        val confirmationText = stringPreferencesKey("confirmationText")
        val offerValidityDays = intPreferencesKey("offerValidityDays")
        val offerIntroText = stringPreferencesKey("offerIntroText")
        val offerClosingText = stringPreferencesKey("offerClosingText")
        val formTemplatesSeeded = booleanPreferencesKey("formTemplatesSeeded")
    }

    val settingsFlow: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        // Up to 0.6.0 street and house number were one field: split once on reading until saved again.
        val (street, houseNumber) = prefs[Keys.houseNumber]?.let { (prefs[Keys.street] ?: "") to it }
            ?: de.chc.rechnung.domain.Address.split(prefs[Keys.street] ?: "")
        BusinessSettings(
            businessName = prefs[Keys.businessName] ?: "",
            ownerName = prefs[Keys.ownerName] ?: "",
            street = street,
            houseNumber = houseNumber,
            noHouseNumber = prefs[Keys.noHouseNumber] ?: false,
            numberSeriesCode = prefs[Keys.numberSeriesCode] ?: "",
            invoiceNumberFormat = prefs[Keys.invoiceNumberFormat] ?: "",
            offerNumberFormat = prefs[Keys.offerNumberFormat] ?: "",
            deliveryNoteNumberFormat = prefs[Keys.deliveryNoteNumberFormat] ?: "",
            postalCode = prefs[Keys.postalCode] ?: "",
            city = prefs[Keys.city] ?: "",
            postalConfirmed = prefs[Keys.postalConfirmed] ?: "",
            country = prefs[Keys.country] ?: "Deutschland",
            email = prefs[Keys.email] ?: "",
            phone = prefs[Keys.phone] ?: "",
            taxNumber = prefs[Keys.taxNumber] ?: "",
            vatId = prefs[Keys.vatId] ?: "",
            iban = prefs[Keys.iban] ?: "",
            bic = prefs[Keys.bic] ?: "",
            bankName = prefs[Keys.bankName] ?: "",
            isKleinunternehmer = prefs[Keys.isKleinunternehmer] ?: true,
            defaultPaymentTermsDays = prefs[Keys.defaultPaymentTermsDays] ?: 14,
            defaultPaymentTerms = PaymentTerms.parse(prefs[Keys.defaultPaymentTerms]),
            pricesIncludeVat = prefs[Keys.pricesIncludeVat] ?: true,
            eInvoice = prefs[Keys.eInvoice] ?: true,
            advanceInvoices = prefs[Keys.advanceInvoices] ?: false,
            endPrices = prefs[Keys.endPrices] ?: false,
            federalState = prefs[Keys.federalState] ?: "",
            holidayMariaeHimmelfahrt = prefs[Keys.holidayMariaeHimmelfahrt] ?: true,
            holidayAugsburg = prefs[Keys.holidayAugsburg] ?: false,
            holidayFronleichnamLocal = prefs[Keys.holidayFronleichnamLocal] ?: false,
            holidaysByCustomer = prefs[Keys.holidaysByCustomer] ?: false,
            showLimitProjection = prefs[Keys.showLimitProjection] ?: false,
            landingPage = prefs[Keys.landingPage] ?: "HOME",
            invoiceNumberPrefix = prefs[Keys.invoiceNumberPrefix] ?: "",
            nextInvoiceSequence = prefs[Keys.nextInvoiceSequence] ?: 1,
            invoiceNumberDigits = prefs[Keys.invoiceNumberDigits] ?: 4,
            numberSequenceYear = prefs[Keys.numberSequenceYear] ?: 0,
            phoneLabel = prefs[Keys.phoneLabel] ?: "Tel.",
            headerExtraLine = prefs[Keys.headerExtraLine] ?: "",
            accountHolder = prefs[Keys.accountHolder] ?: "",
            introText = prefs[Keys.introText] ?: BusinessSettings.DEFAULT_INTRO_TEXT,
            closingText = prefs[Keys.closingText] ?: BusinessSettings.DEFAULT_CLOSING_TEXT,
            confirmationText = prefs[Keys.confirmationText] ?: BusinessSettings.DEFAULT_CONFIRMATION_TEXT,
            offerValidityDays = prefs[Keys.offerValidityDays] ?: BusinessSettings.DEFAULT_OFFER_VALIDITY_DAYS,
            offerIntroText = (prefs[Keys.offerIntroText] ?: BusinessSettings.DEFAULT_OFFER_INTRO_TEXT).let { if (it == BusinessSettings.OLD_OFFER_INTRO_TEXT) BusinessSettings.DEFAULT_OFFER_INTRO_TEXT else it },
            offerClosingText = prefs[Keys.offerClosingText] ?: BusinessSettings.DEFAULT_OFFER_CLOSING_TEXT,
            toConfirm = prefs[CheckedPreferences.TO_CONFIRM] == true
        )
    }

    suspend fun save(settings: BusinessSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.businessName] = settings.businessName
            prefs[Keys.ownerName] = settings.ownerName
            prefs[Keys.street] = settings.street
            prefs[Keys.houseNumber] = settings.houseNumber
            prefs[Keys.noHouseNumber] = settings.noHouseNumber
            prefs[Keys.numberSeriesCode] = settings.numberSeriesCode
            prefs[Keys.invoiceNumberFormat] = settings.invoiceNumberFormat
            prefs[Keys.offerNumberFormat] = settings.offerNumberFormat
            prefs[Keys.deliveryNoteNumberFormat] = settings.deliveryNoteNumberFormat
            prefs[Keys.postalCode] = settings.postalCode
            prefs[Keys.city] = settings.city
            prefs[Keys.postalConfirmed] = settings.postalConfirmed
            prefs[Keys.country] = settings.country
            prefs[Keys.email] = settings.email
            prefs[Keys.phone] = settings.phone
            prefs[Keys.taxNumber] = settings.taxNumber
            prefs[Keys.vatId] = settings.vatId
            prefs[Keys.iban] = settings.iban
            prefs[Keys.bic] = settings.bic
            prefs[Keys.bankName] = settings.bankName
            prefs[Keys.isKleinunternehmer] = settings.isKleinunternehmer
            prefs[Keys.defaultPaymentTermsDays] = settings.defaultPaymentTermsDays
            prefs[Keys.defaultPaymentTerms] = settings.defaultPaymentTerms.name
            prefs[Keys.pricesIncludeVat] = settings.pricesIncludeVat
            prefs[Keys.eInvoice] = settings.eInvoice
            prefs[Keys.advanceInvoices] = settings.advanceInvoices
            prefs[Keys.endPrices] = settings.endPrices
            prefs[Keys.federalState] = settings.federalState
            prefs[Keys.holidayMariaeHimmelfahrt] = settings.holidayMariaeHimmelfahrt
            prefs[Keys.holidayAugsburg] = settings.holidayAugsburg
            prefs[Keys.holidayFronleichnamLocal] = settings.holidayFronleichnamLocal
            prefs[Keys.holidaysByCustomer] = settings.holidaysByCustomer
            prefs[Keys.showLimitProjection] = settings.showLimitProjection
            prefs[Keys.landingPage] = settings.landingPage
            prefs[Keys.invoiceNumberPrefix] = settings.invoiceNumberPrefix
            prefs[Keys.nextInvoiceSequence] = settings.nextInvoiceSequence
            prefs[Keys.invoiceNumberDigits] = settings.invoiceNumberDigits
            prefs[Keys.numberSequenceYear] = settings.numberSequenceYear
            prefs[Keys.phoneLabel] = settings.phoneLabel
            prefs[Keys.headerExtraLine] = settings.headerExtraLine
            prefs[Keys.accountHolder] = settings.accountHolder
            prefs[Keys.introText] = settings.introText
            prefs[Keys.closingText] = settings.closingText
            prefs[Keys.confirmationText] = settings.confirmationText
            prefs[Keys.offerValidityDays] = settings.offerValidityDays
            prefs[Keys.offerIntroText] = settings.offerIntroText
            prefs[Keys.offerClosingText] = settings.offerClosingText
        }
    }

    // ------------------------------------------------------------ legal consent (first start)

    /** Version of the terms the user confirmed at first start (0 = never). Stored locally and in backups. */
    val consentVersionFlow: Flow<Int> = context.dataStore.data.map { it[intPreferencesKey("legalConsentVersion")] ?: 0 }

    /** When and to which text version the user agreed, e.g. "2026-11-20T09:14 (Fassung 1)"; null = never. */
    val consentInfoFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        val v = prefs[intPreferencesKey("legalConsentVersion")] ?: 0
        val at = prefs[stringPreferencesKey("legalConsentAt")]
        if (v == 0 || at == null) null else "$at (Fassung $v)"
    }

    /** Records the three first-start confirmations (business user, terms, own responsibility) for [version]. */
    suspend fun saveConsent(version: Int, at: java.time.LocalDateTime = java.time.LocalDateTime.now()) {
        context.dataStore.edit { prefs ->
            prefs[intPreferencesKey("legalConsentVersion")] = version
            prefs[stringPreferencesKey("legalConsentAt")] = at.withSecond(0).withNano(0).toString()
            prefs[booleanPreferencesKey("legalBusinessUserConfirmed")] = true
        }
    }

    /** Generic one-time flag: returns true if [flag] was already set, then sets it. */
    suspend fun markOnce(flag: String): Boolean {
        var already = false
        val key = booleanPreferencesKey(flag)
        context.dataStore.edit { prefs ->
            already = prefs[key] == true
            prefs[key] = true
        }
        return already
    }

    /** Clears a [markOnce] flag. Tests only so far (the DataStore outlives a single Robolectric test). */
    internal suspend fun clearFlag(flag: String) {
        context.dataStore.edit { it.remove(booleanPreferencesKey(flag)) }
    }

    /** 0.8.0: small remembered UI choices (list view and sort order per list), stored with the settings. */
    fun uiChoice(key: String, default: String): Flow<String> = context.dataStore.data.map { it[stringPreferencesKey("ui_" + key)] ?: default }

    suspend fun setUiChoice(key: String, value: String) {
        context.dataStore.edit { it[stringPreferencesKey("ui_" + key)] = value }
    }

    /** 0.9.6: DATEV export settings (keys "datev_*"; carried in every backup by [exportRaw]). */
    val datevFlow: Flow<DatevSettings> = context.dataStore.data.map { prefs ->
        val m = prefs.asMap().mapNotNull { (k, v) ->
            if (k.name.startsWith("datev_") && v is String) k.name.removePrefix("datev_") to v else null
        }.toMap()
        DatevSettings.fromMap(m)
    }

    suspend fun saveDatev(s: DatevSettings) {
        context.dataStore.edit { prefs -> s.toMap().forEach { (k, v) -> prefs[stringPreferencesKey("datev_$k")] = v.trim() } }
    }

    /** Reads a flag set by [markOnce] without setting it. */
    suspend fun isMarked(flag: String): Boolean = context.dataStore.data.first()[booleanPreferencesKey(flag)] == true

    /** One-time flag: the two templates modelled on the paper invoice were created (see DefaultTemplates). */
    suspend fun markFormTemplatesSeeded(): Boolean {
        var already = false
        context.dataStore.edit { prefs ->
            already = prefs[Keys.formTemplatesSeeded] == true
            prefs[Keys.formTemplatesSeeded] = true
        }
        return already
    }

    /** Counter floor for [year] (see [BusinessSettings.sequenceFloorFor]). */
    suspend fun sequenceFloorFor(year: Int): Int = settingsFlow.first().sequenceFloorFor(year)

    /**
     * Moves the counter to at least ([year], [next]) — never backwards: a later
     * year always wins, in the same year the higher number wins.
     */
    suspend fun ensureCounterAtLeast(year: Int, next: Int) {
        context.dataStore.edit { prefs ->
            val curYear = prefs[Keys.numberSequenceYear] ?: 0
            val curNext = prefs[Keys.nextInvoiceSequence] ?: 1
            when {
                year > curYear -> { prefs[Keys.numberSequenceYear] = year; prefs[Keys.nextInvoiceSequence] = next }
                year == curYear && next > curNext -> prefs[Keys.nextInvoiceSequence] = next
            }
        }
    }

    /** (year, next running number) as stored; year 0 = not set yet. */
    suspend fun currentCounter(): Pair<Int, Int> {
        val prefs = context.dataStore.data.first()
        return (prefs[Keys.numberSequenceYear] ?: 0) to (prefs[Keys.nextInvoiceSequence] ?: 1)
    }

    // ------------------------------------------------------------ backup / restore

    /**
     * Every stored key with its type, sorted by name (stable output, so an
     * unchanged settings store always produces the same JSON — the automatic
     * backup uses that to skip days without changes). Generic on purpose:
     * settings added in later versions are carried along without touching
     * this code.
     */
    suspend fun exportRaw(): JSONObject {
        val prefs = context.dataStore.data.first().asMap()
        val out = JSONObject()
        for ((key, value) in prefs.entries.sortedBy { it.key.name }) {
            val entry = JSONObject()
            when (value) {
                is Boolean -> entry.put("t", "b").put("v", value)
                is Int -> entry.put("t", "i").put("v", value)
                is Long -> entry.put("t", "l").put("v", value)
                is Float -> entry.put("t", "f").put("v", value.toDouble())
                is Double -> entry.put("t", "d").put("v", value)
                is String -> entry.put("t", "s").put("v", value)
                is Set<*> -> entry.put("t", "ss").put("v", JSONArray(value.map { it.toString() }.sorted()))
                else -> continue
            }
            out.put(key.name, entry)
        }
        return out
    }

    /** Replaces ALL settings with the content of [json] (see [exportRaw]). */
    suspend fun importRaw(json: JSONObject) {
        context.dataStore.edit { prefs ->
            prefs.clear()
            for (name in json.keys()) {
                val entry = json.optJSONObject(name) ?: continue
                when (entry.optString("t")) {
                    "b" -> prefs[booleanPreferencesKey(name)] = entry.getBoolean("v")
                    "i" -> prefs[intPreferencesKey(name)] = entry.getInt("v")
                    "l" -> prefs[longPreferencesKey(name)] = entry.getLong("v")
                    "f" -> prefs[floatPreferencesKey(name)] = entry.getDouble("v").toFloat()
                    "d" -> prefs[doublePreferencesKey(name)] = entry.getDouble("v")
                    "s" -> prefs[stringPreferencesKey(name)] = entry.getString("v")
                    "ss" -> {
                        val arr = entry.getJSONArray("v")
                        prefs[stringSetPreferencesKey(name)] = (0 until arr.length()).map { arr.getString(it) }.toSet()
                    }
                }
            }
        }
    }

    /** 727 (review M2): puts this device's number series back after a restore. */
    /** „Firmendaten & Steuer“ was saved after the settings were lost (773): documents may be numbered again. */
    suspend fun confirmBusinessData() {
        context.dataStore.edit { it.remove(CheckedPreferences.TO_CONFIRM) }
    }

    suspend fun setNumberSeries(code: String) {
        context.dataStore.edit { prefs -> prefs[Keys.numberSeriesCode] = code }
    }

    /** Forgets the stored counter (after deleting the practice data, or when the device's number series changes). */
    suspend fun resetCounter() {
        context.dataStore.edit { prefs ->
            prefs[Keys.numberSequenceYear] = 0
            prefs[Keys.nextInvoiceSequence] = 1
        }
    }

    suspend fun currentNextSequence(): Int = context.dataStore.data.first()[Keys.nextInvoiceSequence] ?: 1
}
