package de.chc.kontor.desktop

import de.chc.kontor.desktop.data.RowMapper
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupContents
import de.chc.rechnung.domain.backup.BackupManifest
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.sql.Connection
import java.sql.DriverManager
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.reflect.full.primaryConstructor

/**
 * Builds TEST Stand files for tests (and as a sample for Claas until the tablet's own TEST file, R2, exists).
 * The database is created from the Room schema JSON in app/schemas – the same tables the tablet has –
 * and filled with TEST data only (CLAUDE.md: never real customer data).
 */
object TestStand {
    val repoRoot: File = File(System.getProperty("kontor.repoRoot") ?: "..").canonicalFile
    fun schemaJson(version: Int): JSONObject =
        JSONObject(File(repoRoot, "app/schemas/de.chc.rechnung.data.AppDatabase/$version.json").readText())

    /** The tablet's own hand-written TEST XRechnung (UBL) sample, read from app/ test resources (read-only). */
    val receivedXml: ByteArray get() = File(repoRoot, "app/src/test/resources/einvoice/ubl-xrechnung-sample.xml").readBytes()

    const val PASSWORD = "TEST-Passwort-123"

    /** Today of the fixture, so overdue/age logic is deterministic. */
    val TODAY: LocalDate = LocalDate.of(2026, 12, 5)

    fun createDb(file: File, version: Int = 24): Connection {
        file.delete()
        val c = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
        val db = schemaJson(version).getJSONObject("database")
        c.createStatement().use { st ->
            val entities = db.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                st.execute(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val idx = e.optJSONArray("indices")
                for (j in 0 until (idx?.length() ?: 0)) st.execute(idx!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = db.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) st.execute(setup.getString(i))
            st.execute("PRAGMA user_version = $version")
        }
        return c
    }

    /** Inserts an entity object (inverse of RowMapper). */
    fun insert(c: Connection, row: Any) {
        val type = row::class
        val table = RowMapper.tableOf(type)
        val existing = RowMapper.columnsIn(c, table)
        if (existing.isEmpty()) return // table does not exist in an older schema
        val props = type.members.associateBy { it.name }
        // Like Room's autoGenerate: an id of 0 means "let SQLite assign one".
        val params = type.primaryConstructor!!.parameters.filter { RowMapper.columnOf(it) in existing }
            .filterNot { it.name == "id" && props["id"]!!.call(row) == 0L }
        val values = params.map { p ->
            val v = props[p.name]!!.call(row)
            when (v) {
                null -> null
                is LocalDate -> v.toEpochDay()
                is Boolean -> if (v) 1 else 0
                is Enum<*> -> v.name
                else -> v
            }
        }
        val sql = "INSERT INTO `$table` (${params.joinToString { "`${RowMapper.columnOf(it)}`" }}) VALUES (${params.joinToString { "?" }})"
        c.prepareStatement(sql).use { ps ->
            values.forEachIndexed { i, v -> ps.setObject(i + 1, v) }
            ps.executeUpdate()
        }
    }

    fun settingsJson(kleinunternehmer: Boolean = true, datev: Boolean = true): String {
        val o = JSONObject()
        fun s(k: String, v: String) = o.put(k, JSONObject().put("t", "s").put("v", v))
        fun b(k: String, v: Boolean) = o.put(k, JSONObject().put("t", "b").put("v", v))
        s("businessName", "TEST Holzhandel Muster"); s("ownerName", "TEST Inhaber")
        s("street", "Teststraße"); s("houseNumber", "1"); s("postalCode", "68519"); s("city", "Viernheim")
        s("taxNumber", "000/000/00000"); s("iban", "DE02120300000000202051"); s("email", "test@example.invalid")
        b("isKleinunternehmer", kleinunternehmer)
        if (datev) { s("datev_beraterNr", "1001"); s("datev_mandantNr", "1") }
        return o.toString()
    }

    /** A plain A4 page that looks like a tablet document (TEST content only) – enough for viewer, print and screenshots. */
    /** Minimal CII document, TEST content – only to check the embedded-XML path, not a valid e-invoice. */
    fun sampleXml(number: String) = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<rsm:CrossIndustryInvoice xmlns:rsm=\"urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100\"><!-- TEST $number --></rsm:CrossIndustryInvoice>".toByteArray()

    fun samplePdf(title: String, embeddedXml: ByteArray? = null): ByteArray {
        PDDocument().use { doc ->
            if (embeddedXml != null) {
                val ef = org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile(doc, ByteArrayInputStream(embeddedXml)).apply { subtype = "text/xml"; size = embeddedXml.size }
                val spec = org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification().apply { file = "factur-x.xml"; fileUnicode = "factur-x.xml"; embeddedFile = ef; embeddedFileUnicode = ef }
                val tree = org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode().apply { names = mapOf("factur-x.xml" to spec) }
                doc.documentCatalog.names = org.apache.pdfbox.pdmodel.PDDocumentNameDictionary(doc.documentCatalog).apply { embeddedFiles = tree }
            }
            val page = PDPage(PDRectangle.A4); doc.addPage(page)
            val bold = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            val reg = PDType1Font(Standard14Fonts.FontName.HELVETICA)
            PDPageContentStream(doc, page).use { cs ->
                fun text(x: Float, y: Float, t: String, f: PDType1Font = reg, size: Float = 10f) { cs.beginText(); cs.setFont(f, size); cs.newLineAtOffset(x, y); cs.showText(t); cs.endText() }
                text(60f, 790f, "TEST Brennholz Muster · Waldstrasse 1 · 68519 Viernheim", reg, 8f)
                text(60f, 740f, "TEST Kundin / Kunde"); text(60f, 726f, "Musterweg 1"); text(60f, 712f, "68519 Viernheim")
                text(400f, 740f, "Datum: 05.12.2026")
                text(60f, 640f, title, bold, 16f)
                cs.setStrokingColor(0.8f, 0.8f, 0.8f); cs.moveTo(60f, 615f); cs.lineTo(535f, 615f); cs.stroke()
                text(60f, 600f, "Pos.  Beschreibung", bold); text(470f, 600f, "Betrag", bold)
                text(60f, 580f, "1     Brennholz Buche, 3 Raummeter"); text(470f, 580f, "285,00 EUR")
                cs.moveTo(60f, 560f); cs.lineTo(535f, 560f); cs.stroke()
                text(380f, 540f, "Gesamt", bold); text(470f, 540f, "285,00 EUR", bold)
                text(60f, 500f, "Gemaess Paragraph 19 UStG wird keine Umsatzsteuer berechnet.", reg, 9f)
                text(60f, 60f, "TEST-Dokument – keine echten Daten", reg, 7f)
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    /** A receipt-like photo (white slip with TEST text). */
    val receiptJpeg: ByteArray by lazy {
        val img = java.awt.image.BufferedImage(360, 540, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(0xE9, 0xE6, 0xDF); g.fillRect(0, 0, 360, 540)
        g.color = java.awt.Color.WHITE; g.fillRect(40, 20, 280, 500)
        g.color = java.awt.Color(0x33, 0x33, 0x33)
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.font = java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, 16); g.drawString("TEST Tankstelle", 70, 70)
        g.font = java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 13)
        listOf("08.11.2026  14:32", "", "Diesel   55,20 l", "         80,50 EUR", "", "MwSt 19%  12,85", "Karte", "", "TEST-Beleg").forEachIndexed { i, t -> g.drawString(t, 70, 110 + i * 22) }
        g.dispose()
        ByteArrayOutputStream().also { javax.imageio.ImageIO.write(img, "jpg", it) }.toByteArray()
    }

    const val TABLET_DEVICE_ID = "android-7e57a001"

    /** Fills a fresh schema-24 DB with a small, realistic TEST business. Returns the DB bytes. */
    fun sampleDb(dir: File, version: Int = 24): ByteArray {
        val f = File(dir, "sample.db")
        createDb(f, version).use { c ->
            insert(c, InvoiceTemplate(id = 1, name = "Komplette Rechnung", isDefault = true))
            insert(c, UnitEntity(id = 1, label = "Raummeter", type = UnitType.values().first()))
            insert(c, AttributeCategory(id = 1, name = "Holzart"))
            insert(c, AttributeOption(id = 1, categoryId = 1, label = "Buche"))
            insert(c, AttributeOption(id = 2, categoryId = 1, label = "Eiche"))
            insert(c, Product(id = 1, name = "Brennholz Buche", unit = "Raummeter", defaultUnitPriceNet = 95.0, unitId = 1,
                attributeValuesJson = AttributeJson.encode(mapOf(1L to AttributeValue.SelectOption(1)))))
            insert(c, Product(id = 2, name = "Lieferung bis 10 km (frei)", unit = "pauschal", defaultUnitPriceNet = 0.0, catalogGroup = "Lieferung"))
            // A two-axis price table (Holzart × Lieferart) as the tablet's PriceMatrix creates it; one cell without a price.
            insert(c, AttributeCategory(id = 2, name = "Lieferart"))
            insert(c, AttributeOption(id = 3, categoryId = 2, label = "Abholung", sortOrder = 0))
            insert(c, AttributeOption(id = 4, categoryId = 2, label = "Lieferung", sortOrder = 1))
            insert(c, PriceMatrixGroup(id = 1, name = "Brennholz", unitId = 1, defaultTaxRate = TaxRateType.REDUCED, axis0CategoryId = 1, axis1CategoryId = 2))
            fun cell(id: Long, wood: Long, del: Long, price: Double, name: String) = insert(c, Product(id = id, name = name, unit = "Raummeter", unitId = 1,
                defaultUnitPriceNet = price, defaultTaxRate = TaxRateType.REDUCED,
                attributeValuesJson = AttributeJson.encode(mapOf(1L to AttributeValue.SelectOption(wood), 2L to AttributeValue.SelectOption(del)))))
            cell(10, 1, 3, 85.0, "Buche · Abholung"); cell(11, 1, 4, 95.0, "Buche · Lieferung")
            cell(12, 2, 3, 100.0, "Eiche · Abholung"); cell(13, 2, 4, 0.0, "Eiche · Lieferung")
            insert(c, Customer(id = 1, name = "TEST Maria Muster", street = "Waldweg", houseNumber = "3", postalCode = "68519", city = "Viernheim",
                phone = "+49 6204 000000", email = "maria@example.invalid", customerNumber = "10001"))
            insert(c, Customer(id = 2, name = "TEST Gasthaus Linde GmbH", street = "Marktplatz", houseNumber = "7", postalCode = "69469", city = "Weinheim",
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, customerNumber = "10002"))
            insert(c, Customer(id = 3, name = "TEST Neukunde Entwurf", customerNumber = "10003", isDraft = true))
            // Invoice 1: issued, paid. 2: issued, overdue with a reminder. 3: draft. 4: cancelled + 5: its Storno.
            insert(c, Invoice(id = 1, invoiceNumber = "2026-001", customerId = 1, templateId = 1, invoiceDate = LocalDate.of(2026, 11, 3),
                status = InvoiceStatus.FINALIZED, invoiceYear = 2026, invoiceSeq = 1, customerNumber = "10001"))
            insert(c, InvoiceLineItem(invoiceId = 1, position = 1, description = "Brennholz Buche", quantity = 3.0, unit = "Raummeter",
                unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED, attributeValuesJson = AttributeJson.encode(mapOf(1L to AttributeValue.SelectOption(1))), sourceProductId = 1))
            insert(c, Payment(invoiceId = 1, amount = 285.0, date = LocalDate.of(2026, 11, 10), note = "bar"))
            insert(c, Invoice(id = 2, invoiceNumber = "2026-002", customerId = 2, templateId = 1, invoiceDate = LocalDate.of(2026, 11, 5),
                status = InvoiceStatus.FINALIZED, invoiceYear = 2026, invoiceSeq = 2, customerNumber = "10002", paymentType = PaymentType.TRANSFER,
                internalNote = "TEST: Zahlt meist nach Erinnerung – anrufen statt mahnen."))
            insert(c, InvoiceLineItem(invoiceId = 2, position = 1, description = "Brennholz Eiche", quantity = 2.0, unit = "Raummeter", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))
            insert(c, InvoiceLineItem(invoiceId = 2, position = 2, description = "Lieferung bis 25 km", quantity = 1.0, unit = "pauschal", unitPriceNet = 25.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Payment(invoiceId = 2, amount = 100.0, date = LocalDate.of(2026, 11, 20)))
            insert(c, Reminder(invoiceId = 2, level = 1, date = LocalDate.of(2026, 11, 25), deadline = LocalDate.of(2026, 12, 5), openAmount = 145.0))
            insert(c, Invoice(id = 3, customerId = 1, templateId = 1, invoiceDate = LocalDate.of(2026, 12, 1)))
            insert(c, InvoiceLineItem(invoiceId = 3, position = 1, description = "Anzündholz", quantity = 5.0, unit = "Sack", unitPriceNet = 6.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Invoice(id = 4, invoiceNumber = "2026-003", customerId = 1, templateId = 1, invoiceDate = LocalDate.of(2026, 11, 12),
                status = InvoiceStatus.CANCELLED, invoiceYear = 2026, invoiceSeq = 3, customerNumber = "10001"))
            insert(c, InvoiceLineItem(invoiceId = 4, position = 1, description = "Brennholz Buche", quantity = 1.0, unit = "Raummeter", unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Invoice(id = 5, invoiceNumber = "2026-004", customerId = 1, templateId = 1, invoiceDate = LocalDate.of(2026, 11, 13),
                status = InvoiceStatus.CANCELLED, invoiceYear = 2026, invoiceSeq = 4, customerNumber = "10001", cancelsInvoiceId = 4))
            insert(c, InvoiceLineItem(invoiceId = 5, position = 1, description = "Brennholz Buche", quantity = -1.0, unit = "Raummeter", unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Invoice(id = 6, invoiceNumber = "Alt 2026-17", customerId = 2, templateId = 1, invoiceDate = LocalDate.of(2026, 6, 1),
                status = InvoiceStatus.FINALIZED, isImported = true, importedGrossTotal = 420.0,
                attachmentPath = "/data/user/0/de.chc.rechnung/files/imported/alt_17.jpg"))
            insert(c, Payment(invoiceId = 6, amount = 420.0, date = LocalDate.of(2026, 6, 20)))
            insert(c, Offer(id = 1, customerId = 2, offerDate = LocalDate.of(2026, 11, 28), validUntil = LocalDate.of(2026, 12, 9),
                offerNumber = "AN-2026-001", offerYear = 2026, offerSeq = 1, kleinunternehmerAtIssue = true))
            insert(c, OfferLineItem(offerId = 1, position = 1, description = "Brennholz Buche, 10 Raummeter", quantity = 10.0, unit = "Raummeter", unitPriceNet = 90.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Order(id = 1, customerId = 1, orderDate = LocalDate.of(2026, 12, 2), bestaetigtAt = LocalDate.of(2026, 12, 2),
                deliveryNoteNumber = "LS-2026-001", deliveryNoteYear = 2026, deliveryNoteSeq = 1))
            insert(c, OrderLineItem(orderId = 1, position = 1, description = "Brennholz Buche", quantity = 2.0, unit = "Raummeter", unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED))
            insert(c, Expense(id = 1, date = LocalDate.of(2026, 11, 8), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL",
                paidWith = PaidWith.CARD.name, fileName = "beleg_1.jpg", createdAt = 0,
                // Already handed to the tax advisor (schema 25+): booking changes need a reason.
                exportedAt = 1_764_000_000_000L))
            insert(c, Expense(id = 2, date = LocalDate.of(2026, 11, 15), supplier = "TEST Baumarkt", gross = 23.9, category = "TOOLS", createdAt = 0))
            // Level B (schema 25+): the tablet installation that wrote this Stand.
            insert(c, de.chc.rechnung.data.DeviceInfo(deviceId = TABLET_DEVICE_ID))
            insert(c, BankStatement(id = 1, year = 2026, month = 11, fileName = "kontoauszug_2026-11.pdf", addedAt = 0))
            insert(c, ReceivedInvoice(id = 1, storedName = "1_TEST-RE-4711.xml", originalName = "TEST-RE-4711.xml", receivedAt = 0,
                sellerName = "TEST Sägewerk Beispiel GmbH", number = "TEST-RE-4711", issueDate = LocalDate.of(2026, 11, 20), dueDate = LocalDate.of(2026, 12, 4),
                grandTotal = 416.5, currency = "EUR", syntax = "UBL", sourceKind = "XML"))
        }
        return f.readBytes().also { f.delete() }
    }

    /** PDFs of the issued documents, as the tablet's "Für den PC" export would add them (R1). */
    fun pcEntries(): Map<String, ByteArray> {
        val docs = listOf(
            Triple("INVOICE", 1L, "2026-001"), Triple("INVOICE", 2L, "2026-002"), Triple("INVOICE", 4L, "2026-003"),
            Triple("STORNO", 5L, "2026-004"), Triple("OFFER", 1L, "AN-2026-001"), Triple("DELIVERY_NOTE", 1L, "LS-2026-001"),
            Triple("REMINDER", 1L, "2026-002"),
        )
        val out = linkedMapOf<String, ByteArray>()
        val list = org.json.JSONArray()
        for ((type, id, number) in docs) {
            val path = "pc/pdf/${type.lowercase()}-$id.pdf"
            val pdf = samplePdf("TEST $type $number", if (type == "INVOICE" || type == "STORNO") sampleXml(number) else null)
            out[path] = pdf
            list.put(JSONObject().put("type", type).put("id", id).put("number", number).put("file", path.substringAfterLast('/'))
                .put("sha256", MessageDigest.getInstance("SHA-256").digest(pdf).joinToString("") { "%02x".format(it) }).put("zugferd", type == "INVOICE"))
        }
        out["pc/index.json"] = JSONObject().put("pcExportVersion", 1).put("createdAt", "2026-12-05T18:40:00+01:00")
            .put("deviceLabel", "Hauptgerät").put("seriesCode", "").put("appVersion", "0.9.10").put("dbVersion", 27)
            .put("documents", list).toString(2).toByteArray()
        return out
    }

    /** A complete Stand file. [encrypted] uses [PASSWORD]. */
    fun standFile(
        encrypted: Boolean = true, dbVersion: Int = 27, formatVersion: Int = 2, withPc: Boolean = true,
        settings: String = settingsJson(), createdAt: String = "2026-12-05T18:40:00",
    ): ByteArray {
        val dir = Files.createTempDirectory("teststand").toFile()
        val db = sampleDb(dir, dbVersion.coerceIn(22, 27))
        dir.deleteRecursively()
        val manifest = BackupManifest(formatVersion = formatVersion, createdAt = createdAt, appVersion = "0.9.7", dbVersion = dbVersion,
            customers = 3, invoices = 6, finalizedInvoices = 5, lastInvoiceNumber = "2026-004", nextInvoiceSequence = 5, nextInvoiceYear = 2026)
        val files = mapOf(
            "belege/beleg_1.jpg" to receiptJpeg,
            "belege/kontoauszug_2026-11.pdf" to samplePdf("TEST Kontoauszug 11/2026"),
            "imported/alt_17.jpg" to receiptJpeg,
            "received/1_TEST-RE-4711.xml" to receivedXml,
        )
        var zip = BackupArchive.write(BackupContents(manifest, db, settings, files, "{}"))
        if (withPc) zip = addEntries(zip, pcEntries())
        return if (encrypted) BackupArchive.encrypt(zip, PASSWORD) else zip
    }

    fun addEntries(zip: ByteArray, extra: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            ZipInputStream(ByteArrayInputStream(zip)).use { input ->
                while (true) {
                    val e = input.nextEntry ?: break
                    z.putNextEntry(ZipEntry(e.name)); z.write(input.readBytes()); z.closeEntry()
                }
            }
            for ((name, bytes) in extra) { z.putNextEntry(ZipEntry(name)); z.write(bytes); z.closeEntry() }
        }
        return out.toByteArray()
    }
}
