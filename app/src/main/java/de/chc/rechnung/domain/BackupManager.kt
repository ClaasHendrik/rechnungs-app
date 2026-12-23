package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Builds a full, human-readable JSON copy of everything stored in the app.
 * Since 0.5.0 it is written into every backup as `daten_lesbar.json` — so the
 * data stays readable even without the app — but it is NOT what a restore
 * uses: restoring takes the database file itself (see
 * [de.chc.rechnung.domain.backup.BackupService]), which also lets Room migrate
 * backups made by older app versions.
 */
object BackupManager {
    const val SCHEMA_VERSION = 1

    suspend fun buildBackupJson(app: RechnungApp): String {
        val db = app.database
        val settings = app.settingsRepository.settingsFlow.first()

        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", LocalDate.now().toString())

        root.put("businessSettings", JSONObject().apply {
            put("businessName", settings.businessName)
            put("ownerName", settings.ownerName)
            put("street", settings.street)
            put("houseNumber", settings.houseNumber)
            put("numberSeriesCode", settings.numberSeriesCode)
            put("postalCode", settings.postalCode)
            put("city", settings.city)
            put("country", settings.country)
            put("email", settings.email)
            put("phone", settings.phone)
            put("taxNumber", settings.taxNumber)
            put("vatId", settings.vatId)
            put("iban", settings.iban)
            put("bic", settings.bic)
            put("bankName", settings.bankName)
            put("isKleinunternehmer", settings.isKleinunternehmer)
            put("defaultPaymentTermsDays", settings.defaultPaymentTermsDays)
            put("invoiceNumberPrefix", settings.invoiceNumberPrefix)
            put("nextInvoiceSequence", settings.nextInvoiceSequence)
            put("invoiceNumberDigits", settings.invoiceNumberDigits)
            put("phoneLabel", settings.phoneLabel)
            put("headerExtraLine", settings.headerExtraLine)
            put("accountHolder", settings.accountHolder)
            put("introText", settings.introText)
            put("closingText", settings.closingText)
            put("confirmationText", settings.confirmationText)
        })

        val customers = db.customerDao().observeAll().first()
        root.put("customers", JSONArray().apply {
            customers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("customerNumber", c.customerNumber); put("name", c.name); put("street", c.street); put("houseNumber", c.houseNumber)
                    put("postalCode", c.postalCode); put("city", c.city); put("country", c.country)
                    put("email", c.email); put("phone", c.phone); put("vatId", c.vatId)
                    put("taxStatus", c.taxStatus.name); put("taxRelevant", c.taxRelevant); put("notes", c.notes); put("contactRole", c.contactRole.name)
                })
            }
        })

        val categories = db.attributeCategoryDao().observeAll().first()
        root.put("attributeCategories", JSONArray().apply {
            categories.forEach { cat ->
                put(JSONObject().apply {
                    put("id", cat.id); put("name", cat.name); put("valueType", cat.valueType.name)
                    put("unit", cat.unit); put("sortOrder", cat.sortOrder)
                })
            }
        })
        val options = db.attributeOptionDao().observeAll().first()
        root.put("attributeOptions", JSONArray().apply {
            options.forEach { o ->
                put(JSONObject().apply {
                    put("id", o.id); put("categoryId", o.categoryId); put("label", o.label); put("sortOrder", o.sortOrder)
                })
            }
        })

        val products = db.productDao().observeAll().first()
        root.put("products", JSONArray().apply {
            products.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("name", p.name); put("description", p.description); put("unit", p.unit)
                    put("defaultUnitPriceNet", p.defaultUnitPriceNet); put("defaultTaxRate", p.defaultTaxRate.name)
                    put("attributeValuesJson", p.attributeValuesJson); put("catalogGroup", p.catalogGroup); put("productUse", p.productUse.name); p.purchasePriceNet?.let { put("purchasePriceNet", it) }
                })
            }
        })

        val templates = db.invoiceTemplateDao().observeAll().first()
        root.put("invoiceTemplates", JSONArray().apply {
            templates.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("name", t.name); put("mode", t.mode.name)
                    put("pageWidthMm", t.pageWidthMm); put("pageHeightMm", t.pageHeightMm)
                    put("fieldPositionsJson", t.fieldPositionsJson)
                    put("lineItemsStartYMm", t.lineItemsStartYMm); put("lineItemsRowHeightMm", t.lineItemsRowHeightMm)
                    put("lineItemsMaxRows", t.lineItemsMaxRows); put("lineItemColumnsJson", t.lineItemColumnsJson)
                    put("isDefault", t.isDefault)
                    put("overlayOptionsJson", t.overlayOptionsJson)
                })
            }
        })

        val invoices = db.invoiceDao().observeAll().first()
        val invoicesJson = JSONArray()
        for (inv in invoices) {
            val lineItems = db.invoiceLineItemDao().getForInvoice(inv.id)
            val payments = db.paymentDao().getForInvoice(inv.id)
            invoicesJson.put(JSONObject().apply {
                put("id", inv.id); put("invoiceNumber", inv.invoiceNumber)
                put("customerId", inv.customerId); put("templateId", inv.templateId)
                put("invoiceDate", inv.invoiceDate.toString())
                put("performanceDate", inv.performanceDate?.toString()); put("performanceEndDate", inv.performanceEndDate?.toString()); put("recurringId", inv.recurringId); put("introText", inv.introText)
                put("paymentTermsDays", inv.paymentTermsDays); put("status", inv.status.name)
                put("kleinunternehmerAtIssue", inv.kleinunternehmerAtIssue)
                put("discountPercent", inv.discountPercent)
                put("taxRelevant", inv.taxRelevant)
                put("deliveryAddressEnabled", inv.deliveryAddressEnabled)
                put("deliveryName", inv.deliveryName); put("deliveryStreet", inv.deliveryStreet); put("deliveryHouseNumber", inv.deliveryHouseNumber)
                put("numberSeries", inv.numberSeries); put("customerNumber", inv.customerNumber); put("cancelsInvoiceId", inv.cancelsInvoiceId)
                put("deliveryPostalCode", inv.deliveryPostalCode); put("deliveryCity", inv.deliveryCity)
                put("notes", inv.notes)
                put("isImported", inv.isImported)
                put("importedGrossTotal", inv.importedGrossTotal)
                put("paymentType", inv.paymentType.name)
                put("installmentCount", inv.installmentCount)
                put("installmentInterval", inv.installmentInterval.name)
                put("firstDueDate", inv.firstDueDate?.toString())
                put("invoiceKind", inv.invoiceKind.name); put("partialNo", inv.partialNo); put("advanceGroupId", inv.advanceGroupId); put("advanceLabel", inv.advanceLabel); put("deductionsCombined", inv.deductionsCombined)
                // The scan itself (attachmentPath) stays on the device: a JSON backup can't carry it.
                put("lineItems", JSONArray().apply {
                    lineItems.forEach { li ->
                        put(JSONObject().apply {
                            put("id", li.id); put("position", li.position); put("description", li.description)
                            put("quantity", li.quantity); put("unit", li.unit); put("unitPriceNet", li.unitPriceNet)
                            put("taxRateType", li.taxRateType.name); put("attributeValuesJson", li.attributeValuesJson)
                            put("sourceProductId", li.sourceProductId); put("deductsInvoiceId", li.deductsInvoiceId)
                        })
                    }
                })
                put("payments", JSONArray().apply {
                    payments.forEach { pay ->
                        put(JSONObject().apply {
                            put("id", pay.id); put("amount", pay.amount); put("date", pay.date.toString()); put("note", pay.note)
                        })
                    }
                })
            })
        }
        root.put("invoices", invoicesJson)

        // 730: recurring invoices (plans + positions).
        root.put("recurringInvoices", JSONArray().apply {
            val rdao = db.recurringInvoiceDao()
            for (plan in rdao.getAll()) put(JSONObject().apply {
                put("id", plan.id); put("name", plan.name); put("customerId", plan.customerId); put("templateId", plan.templateId)
                put("interval", plan.interval.name); put("monthsMask", plan.monthsMask); put("nextPeriodStart", plan.nextPeriodStart.toString())
                put("endDate", plan.endDate?.toString()); put("active", plan.active); put("notes", plan.notes); put("introText", plan.introText)
                put("lineItems", JSONArray().apply {
                    rdao.linesFor(plan.id).forEach { li ->
                        put(JSONObject().apply {
                            put("position", li.position); put("description", li.description); put("quantity", li.quantity)
                            put("unit", li.unit); put("unitPriceNet", li.unitPriceNet); put("taxRateType", li.taxRateType.name)
                            put("sourceProductId", li.sourceProductId)
                        })
                    }
                })
            })
        })

        val offersJson = JSONArray()
        for (offer in db.offerDao().getAll()) {
            offersJson.put(JSONObject().apply {
                put("id", offer.id); put("offerNumber", offer.offerNumber); put("customerId", offer.customerId)
                put("offerDate", offer.offerDate.toString()); put("validUntil", offer.validUntil.toString())
                put("introText", offer.introText); put("closingText", offer.closingText); put("notes", offer.notes)
                put("deliveryAddressEnabled", offer.deliveryAddressEnabled)
                put("deliveryName", offer.deliveryName); put("deliveryStreet", offer.deliveryStreet); put("deliveryHouseNumber", offer.deliveryHouseNumber)
                put("deliveryPostalCode", offer.deliveryPostalCode); put("deliveryCity", offer.deliveryCity)
                put("numberSeries", offer.numberSeries)
                put("acceptedAt", offer.acceptedAt?.toString()); put("rejectedAt", offer.rejectedAt?.toString())
                put("invoiceId", offer.invoiceId); put("orderId", offer.orderId)
                put("lineItems", JSONArray().apply {
                    db.offerLineItemDao().getForOffer(offer.id).forEach { li ->
                        put(JSONObject().apply {
                            put("id", li.id); put("position", li.position); put("description", li.description)
                            put("quantity", li.quantity); put("unit", li.unit); put("unitPriceNet", li.unitPriceNet)
                            put("taxRateType", li.taxRateType.name); put("attributeValuesJson", li.attributeValuesJson)
                            put("sourceProductId", li.sourceProductId)
                        })
                    }
                })
            })
        }
        root.put("offers", offersJson)

        return root.toString(2)
    }
}
