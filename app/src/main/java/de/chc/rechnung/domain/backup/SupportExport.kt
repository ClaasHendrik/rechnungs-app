package de.chc.rechnung.domain.backup

import android.database.sqlite.SQLiteDatabase
import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * "Anonymisierte Kopie für den Support" (0.7.2): the same archive format as a backup, but every
 * personal or business-identifying field replaced, so a user can send it to us for analysing a
 * problem. Kept: amounts, dates, invoice/offer numbers, quantities, product names and catalogs,
 * statuses and all non-identifying settings. Replaced or cleared: customer names, addresses,
 * phone, e-mail, USt-IdNr., notes, delivery addresses, payment notes, the snapshots frozen on
 * issued invoices, own business data, bank details, tax number, all photos/scans. Never
 * encrypted (it is meant to be sent), never restorable over real data by accident: the
 * manifest marks it as anonymised.
 */
object SupportExport {

    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    /** Business setting keys that identify the business; replaced with neutral placeholders. */
    private val SETTINGS_PLACEHOLDERS = mapOf(
        "businessName" to "Beispielbetrieb", "ownerName" to "Inhaber", "street" to "Musterstraße", "houseNumber" to "1",
        "postalCode" to "00000", "city" to "Musterstadt", "email" to "", "phone" to "", "taxNumber" to "00/000/00000",
        "vatId" to "", "iban" to "", "bic" to "", "bankName" to "", "accountHolder" to "", "headerExtraLine" to "",
        // 729 (review M3): numbers that identify the business at its tax office, and free texts that may name people.
        "datev_beraterNr" to "", "datev_mandantNr" to "", "postalConfirmed" to "",
        "introText" to "(Text entfernt)", "closingText" to "(Text entfernt)", "confirmationText" to "(Text entfernt)",
        "offerIntroText" to "(Text entfernt)", "offerClosingText" to "(Text entfernt)", "defaultPaymentTerms" to "(Text entfernt)"
    )

    suspend fun create(app: RechnungApp): File = withContext(Dispatchers.IO) {
        BackupService.collect(app).use { contents ->
        val tmp = File(app.cacheDir, "support_anon.db").apply { delete(); contents.database.open().use { i -> outputStream().use { i.copyTo(it) } } }
        SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> anonymize(db) }
        
        val settings = JSONObject(contents.settingsJson)
        for ((key, value) in SETTINGS_PLACEHOLDERS) {
            if (settings.has(key)) settings.put(key, JSONObject().put("t", "s").put("v", value))
        }
        val manifest = contents.manifest.copy(appVersion = contents.manifest.appVersion + " (anonymisiert)")
        val anon = BackupContents(manifest, FileBlob(tmp), settings.toString(), emptyMap(), null)
        val name = "RechnungsApp_Support_anonymisiert_" + LocalDateTime.now().format(nameFmt) + ".zip"
        de.chc.rechnung.ui.ShareHelper.cacheFile(app, name).also { try { BackupService.writeChecked(anon, it, null) } finally { tmp.delete() } }
        }
    }

    /** All replacements, in SQL so nothing has to be loaded into memory. Public for the test. */
    fun anonymize(db: SQLiteDatabase) {
        // Overwrite old values on disk too, then compact - deleted text must not linger in free pages.
        db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
        // Drop every trigger in this copy (Level B change stamps, 727 GoBD guards): anonymising must stamp nothing and
        // may overwrite issued invoices. Only this throw-away copy is affected; the app recreates them on every open.
        db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'trigger'", null).use { c ->
            val names = buildList { while (c.moveToNext()) add(c.getString(0)) }
            names.forEach { db.execSQL("DROP TRIGGER IF EXISTS `$it`") }
        }
        db.execSQL(
            "UPDATE customers SET name = 'Kunde ' || id, street = 'Musterstraße', houseNumber = CAST(id AS TEXT), " +
                "postalCode = '00000', city = 'Musterstadt', email = '', phone = '', vatId = CASE WHEN vatId = '' THEN '' ELSE 'XX000000000' END, notes = ''"
        )
        for (table in listOf("invoices", "orders", "offers", "recurring_invoices")) {
            db.execSQL(
                "UPDATE $table SET deliveryName = CASE WHEN deliveryName = '' THEN '' ELSE 'Lieferadresse' END, deliveryStreet = '', " +
                    "deliveryHouseNumber = '', deliveryPostalCode = '', deliveryCity = '', notes = ''"
            )
        }
        db.execSQL("UPDATE invoices SET attachmentPath = NULL, customerSnapshotJson = NULL, issuerSnapshotJson = NULL")
        db.execSQL("UPDATE invoice_templates SET backgroundImagePath = NULL")
        db.execSQL("UPDATE payments SET note = ''")
        // 0.9.6 receipts / bank statements (+ 37 bank lines): anonymised by the module itself (M #11.2); files are never part of the support copy.
        de.chc.rechnung.belege.BelegeBackupPart.anonymiseForSupport(db)
        // Level B (schema 25): internal notes, correction texts and device ids out (stamp triggers were dropped above).
        runCatching {
            for (t in listOf("invoices", "orders", "offers")) db.execSQL("UPDATE $t SET internalNote = '', internalNoteChangedBy = CASE WHEN internalNoteChangedBy = '' THEN '' ELSE 'Gerät' END")
            for (t in listOf("customers")) db.execSQL("UPDATE $t SET changedBy = CASE WHEN changedBy = '' THEN '' ELSE 'Gerät' END")
            db.execSQL("UPDATE device_info SET deviceId = 'Gerät', writingAs = NULL")
        }
        // 722 (schema 26): confirmed-address keys contain PLZ and Ort.
        runCatching {
            db.execSQL("UPDATE customers SET postalConfirmed = ''")
            for (t in listOf("invoices", "orders", "offers")) db.execSQL("UPDATE $t SET deliveryPostalConfirmed = ''")
        }
        // 729 (review M3): Leitweg-ID, offer texts, supplier data of received e-invoices, and free line texts.
        runCatching { db.execSQL("UPDATE customers SET buyerReference = CASE WHEN buyerReference = '' THEN '' ELSE 'LEITWEG-ID' END") }
        runCatching { db.execSQL("UPDATE offers SET introText = '', closingText = ''") }
        runCatching { db.execSQL("UPDATE invoices SET paymentTerms = '', attributeSnapshotJson = NULL") }
        runCatching {
            db.execSQL("UPDATE received_invoices SET sellerName = 'Lieferant ' || id, number = 'R-' || id, originalName = 'Datei-' || id")
        }
        // 730: plan names often carry an address ("Treppenhaus Lindenweg 8").
        runCatching { db.execSQL("UPDATE recurring_invoices SET name = 'Wiederkehrend ' || id") }
        // 736: project names, site addresses and notes, the names of the people and what they did.
        runCatching { db.execSQL("UPDATE projects SET name = 'Projekt ' || id, siteStreet = '', siteHouseNumber = '', sitePostalCode = '', siteCity = '', notes = ''") }
        runCatching { db.execSQL("UPDATE time_entries SET worker = CASE WHEN worker = '' THEN '' ELSE 'Person' END, activity = COALESCE((SELECT p.name FROM products p WHERE p.id = time_entries.productId), CASE WHEN activity = '' THEN '' ELSE 'Tätigkeit' END), description = ''") }
        // 764 (Termine): titles, notes, addresses and the people's names of appointments.
        runCatching { db.execSQL("UPDATE appointments SET title = 'Termin ' || id, notes = '', street = '', houseNumber = '', postalCode = '', city = ''") }
        runCatching { db.execSQL("UPDATE appointment_workers SET worker = 'Person ' || rowid") }
        // Schema 43: IBANs, extra addresses and the address change log.
        runCatching { db.execSQL("UPDATE customers SET iban = CASE WHEN iban = '' THEN '' ELSE 'DE00000000000000000000' END") }
        runCatching { db.execSQL("UPDATE customer_addresses SET label = CASE WHEN label = '' THEN '' ELSE 'Adresse ' || id END, street = 'Musterstraße', houseNumber = CAST(id AS TEXT), postalCode = '00000', city = 'Musterstadt'") }
        runCatching { db.execSQL("DELETE FROM customer_address_log") }
        runCatching { db.execSQL("DELETE FROM request_keys") }
        // 731: own intro texts can name an object or an occasion.
        for (t in listOf("invoices", "recurring_invoices")) runCatching { db.execSQL("UPDATE $t SET introText = CASE WHEN introText IS NULL THEN NULL ELSE '(Text entfernt)' END") }
        // 732: the job label may name a site or a customer ("Badsanierung Müller").
        runCatching { db.execSQL("UPDATE invoices SET advanceLabel = CASE WHEN advanceLabel = '' THEN '' ELSE 'Vorhaben ' || COALESCE(advanceGroupId, id) END") }
        // A line linked to a product gets the product's name (kept anyway); a free line becomes "Position n".
        for (t in listOf("invoice_line_items", "order_line_items", "offer_line_items", "recurring_invoice_lines")) runCatching {
            db.execSQL(
                "UPDATE $t SET description = COALESCE((SELECT p.name FROM products p WHERE p.id = $t.sourceProductId), " +
                    "'Position ' || (position + 1))"
            )
        }
        db.execSQL("VACUUM")
    }
}
