package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.zeiten.DraftInvoiceFromProject
import de.chc.rechnung.zeiten.Project
import java.time.LocalDate

/**
 * The invoicing side of [DraftInvoiceFromProject] (module "Zeiten & Projekte", 736): a normal draft invoice – no number
 * yet, fully editable – for the project's customer. The site address becomes the delivery address, the first and last
 * day of the billed work the Leistungszeitraum (a single day stays a Leistungsdatum).
 */
class InvoiceFromProjectCreator(private val invoiceRepository: InvoiceRepository, private val db: AppDatabase) : DraftInvoiceFromProject {
    override suspend fun create(project: Project, customerId: Long, lines: List<InvoiceLineItem>, from: LocalDate, to: LocalDate, templateId: Long,
                                entryIds: List<Long>): Long {
        val customer = db.customerDao().getById(customerId)
        val invoice = Invoice(
            customerId = customerId,
            templateId = templateId,
            invoiceDate = LocalDate.now(),
            performanceDate = from,
            performanceEndDate = to.takeIf { it != from },
            status = InvoiceStatus.DRAFT,
            taxRelevant = customer?.taxRelevant ?: true,
            deliveryAddressEnabled = project.siteAddressEnabled,
            deliveryName = if (project.siteAddressEnabled) project.name else "",
            deliveryStreet = if (project.siteAddressEnabled) project.siteStreet else "",
            deliveryHouseNumber = if (project.siteAddressEnabled) project.siteHouseNumber else "",
            deliveryPostalCode = if (project.siteAddressEnabled) project.sitePostalCode else "",
            deliveryCity = if (project.siteAddressEnabled) project.siteCity else "",
        )
        return invoiceRepository.saveNewDraft(invoice, lines)
    }
}
