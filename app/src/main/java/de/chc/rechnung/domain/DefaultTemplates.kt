package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.FieldPosition
import de.chc.rechnung.data.FixedRow
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.LineItemColumn
import de.chc.rechnung.data.LineItemColumnKey
import de.chc.rechnung.data.OverlayOptions
import de.chc.rechnung.data.TemplateField
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.data.TemplateMode
import kotlinx.coroutines.flow.first

/**
 * The two Vordrucke modelled on the existing paper invoice of the firewood
 * business, created once (on the first start of a version that has them):
 *
 * 1. "Brennholz-Rechnung (Normalpapier)" — FORM_LAYOUT, the complete invoice
 *    in the paper form's style on plain paper. Made the default for new invoices.
 * 2. "Brennholz-Vordruck (Überdruck auf Papierformular)" — OVERLAY that only
 *    fills the blanks of the printed paper form. Positions were estimated
 *    from a photo of the form and MUST be checked with a test print on the
 *    real paper (and fine-tuned in the Vordruck editor) before real use.
 *
 * No business data (name, address, bank) is stored in the templates — it
 * comes from Optionen at print time.
 */
object DefaultTemplates {

    // Plain names since 0.6.1 (D16); renamed once on existing devices, see [renameOnce].
    const val FORM_NAME = "Komplette Rechnung auf weißem Papier"
    const val OVERLAY_NAME = "Papier-Vordruck ausfüllen (2026)"
    const val OVERLAY_NO_YEAR_NAME = "Papier-Vordruck ausfüllen (ab 2027, ohne Jahr)"

    private val oldNames = mapOf(
        "Brennholz-Rechnung (Normalpapier)" to FORM_NAME,
        "Brennholz-Vordruck (Überdruck auf Papierformular)" to OVERLAY_NAME,
        "Brennholz-Vordruck ohne Jahr (ab 2027 – Positionen prüfen)" to OVERLAY_NO_YEAR_NAME
    )

    /** One-line explanation shown under the layout name in the picker (D16). */
    fun description(template: InvoiceTemplate): String = when {
        template.name == OVERLAY_NO_YEAR_NAME -> "Druckt nur die Einträge auf die neuen Formulare ohne Jahreszahl. Noch nicht eingemessen – vorher Probedruck."
        template.mode == TemplateMode.OVERLAY_ON_BLANK -> "Druckt nur die Einträge auf Ihre vorgedruckten Formulare. PDF und Teilen zeigen trotzdem die komplette Rechnung."
        else -> "Die App druckt alles: Briefkopf, Tabelle, Summen. Für jeden Drucker und als PDF."
    }

    private suspend fun renameOnce(app: RechnungApp) {
        if (app.settingsRepository.isMarked("templateNames061")) return
        val dao = app.database.invoiceTemplateDao()
        app.database.withTransaction {
            for (t in dao.observeAll().first()) {
                oldNames[t.name]?.let { dao.upsert(t.copy(name = it)) }
            }
        }
        app.settingsRepository.markOnce("templateNames061")
    }

    /** Creates the forms once. The marks are set after the forms: a start that was cut off is done again, without a second copy of any form. */
    suspend fun ensure(app: RechnungApp) {
        val dao = app.database.invoiceTemplateDao()
        val settings = app.settingsRepository
        suspend fun has(name: String) = dao.observeAll().first().any { it.name == name }
        renameOnce(app)
        if (!settings.isMarked("overlayNoYearSeeded")) {
            app.database.withTransaction { if (!has(OVERLAY_NO_YEAR_NAME)) dao.upsert(paperFormOverlayWithoutYear()) }
            settings.markOnce("overlayNoYearSeeded")
        }
        if (settings.isMarked("formTemplatesSeeded")) return
        app.database.withTransaction {
            if (!has(FORM_NAME)) {
                val formId = dao.upsert(
                    InvoiceTemplate(
                        name = FORM_NAME,
                        mode = TemplateMode.FORM_LAYOUT,
                        fieldPositionsJson = TemplateJson.encodeFieldPositions(TemplateJson.defaultOverlayFieldPositions()),
                        lineItemColumnsJson = TemplateJson.encodeColumns(TemplateJson.defaultColumns())
                    )
                )
                dao.setDefault(formId)
            }
            if (!has(OVERLAY_NAME)) dao.upsert(paperFormOverlay())
        }
        settings.markFormTemplatesSeeded()
    }

    /**
     * Variant for new paper forms WITHOUT a pre-printed year ("Rechnungsnr: ______",
     * "Datum: __.__.____"): prints the full number (2027-001) and the full date.
     * Positions are taken over from the old form and must be calibrated on the
     * new form (test print, then fine-tune in the Vordruck editor). If the
     * number field turns out too narrow, switch the field to "Rechnungsnummer
     * kurz (27-001)" there — PDF and exports always carry the full number.
     */
    fun paperFormOverlayWithoutYear(): InvoiceTemplate {
        val base = paperFormOverlay()
        val positions = TemplateJson.decodeFieldPositions(base.fieldPositionsJson).toMutableMap()
        positions.remove(TemplateField.INVOICE_DATE_SHORT)?.let { positions[TemplateField.INVOICE_DATE] = it }
        positions.remove(TemplateField.INVOICE_NUMBER_SHORT)?.let { positions[TemplateField.INVOICE_NUMBER] = it }
        return base.copy(name = OVERLAY_NO_YEAR_NAME, fieldPositionsJson = TemplateJson.encodeFieldPositions(positions))
    }

    /** Estimated from a photo of the paper form (A4); see class doc — calibrate before use. */
    fun paperFormOverlay(): InvoiceTemplate = InvoiceTemplate(
        name = OVERLAY_NAME,
        mode = TemplateMode.OVERLAY_ON_BLANK,
        fieldPositionsJson = TemplateJson.encodeFieldPositions(
            mapOf(
                // "Kunde:" — three pre-printed lines about 6.8 mm apart
                TemplateField.CUSTOMER_NAME to FieldPosition(27f, 43.3f, 11f),
                TemplateField.CUSTOMER_ADDRESS to FieldPosition(27f, 50f, 11f),
                // "Datum: __.__.2026" — day and month only, the year is printed
                TemplateField.INVOICE_DATE_SHORT to FieldPosition(152f, 70.3f, 11f),
                // "Rechnungsnr: 2026___" — only the running number, the year is printed
                TemplateField.INVOICE_NUMBER_SHORT to FieldPosition(74f, 78.5f, 11f),
                // Start of the "Menge" blanks of the first row
                TemplateField.LINE_ITEMS_TABLE to FieldPosition(27.5f, 115f, 10.5f),
                // "Gesamtsumme: ____ Euro" / "Rechnungsbetrag: ____ Euro" — right edge of the blanks
                TemplateField.SUBTOTAL to FieldPosition(159f, 155.5f, 11f, align = HAlign.RIGHT),
                TemplateField.TOTAL to FieldPosition(159f, 169f, 11f, bold = true, align = HAlign.RIGHT)
            )
        ),
        lineItemsStartYMm = 115f,
        lineItemsRowHeightMm = 6.53f,
        lineItemsMaxRows = 5,
        lineItemColumnsJson = TemplateJson.encodeColumns(
            mapOf(
                LineItemColumnKey.QUANTITY to LineItemColumn(0f, 15f),
                LineItemColumnKey.UNIT_PRICE to LineItemColumn(64f, 14f, HAlign.RIGHT),
                LineItemColumnKey.LINE_TOTAL to LineItemColumn(115f, 14f, HAlign.RIGHT)
            )
        ),
        overlayOptionsJson = TemplateJson.encodeOverlayOptions(
            OverlayOptions(
                bareAmounts = true,
                lineSpacingMm = 6.7f,
                fixedRows = listOf(
                    FixedRow("Nadelholz", listOf("nadel", "fichte", "kiefer", "tanne", "lärche", "douglas")),
                    FixedRow("Buchenholz", listOf("buche")),
                    FixedRow("Mischholz", listOf("misch")),
                    FixedRow("Sonstiges", emptyList(), fallback = true),
                    FixedRow("Lieferung", listOf("lieferung", "anfahrt", "transport"), showUnitPrice = false, matchAtStart = true)
                )
            )
        )
    )
}
