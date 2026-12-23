package de.chc.zeiten

import android.content.Context
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.zeiten.DraftInvoiceFromProject
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/**
 * „Rechnung erstellen“ in the Zeiten app: Kontor makes the draft (Z #38: draft only, Kontor checks customer and
 * lines). A refusal – or no Kontor at all – comes back as [Zeiten.Locked] with a German message, which the
 * shared dialog already shows; nothing is marked as billed then.
 */
class KontorDraftInvoice(private val context: Context) : DraftInvoiceFromProject {
    override suspend fun create(project: Project, customerId: Long, lines: List<InvoiceLineItem>, from: LocalDate, to: LocalDate, templateId: Long,
                                entryIds: List<Long>): Long {
        val request = C.DraftRequest(
            project.id, project.name, customerId, from.toString(), to.toString(), templateId,
            lines.map { C.Line(it.position, it.description, BigDecimal.valueOf(it.quantity).stripTrailingZeros().toPlainString(), it.unit,
                BigDecimal.valueOf(it.unitPriceNet).toPlainString(), it.taxRateType.name, it.sourceProductId) },
            project.siteStreet, project.siteHouseNumber, project.sitePostalCode, project.siteCity, project.siteAddressEnabled,
            entryIds,
        )
        val arg = C.draftRequestJson(request)
        val answer = withContext(Dispatchers.IO) {
            runCatching { PendingRequests.send(context, C.DRAFT_FROM_PROJECT + arg) { KontorData.call(context, C.DRAFT_FROM_PROJECT, arg, it) } }.getOrNull()
        }
            ?: throw Zeiten.Locked("Kontor ist nicht erreichbar. Rechnungen entstehen in Kontor – bitte Kontor installieren oder öffnen.")
        val result = C.draftResult(C.json(answer))
        return result.invoiceId?.takeIf { result.ok } ?: throw Zeiten.Locked(de.chc.verbund.KontorZeitenContract.calm(result.error, "Kontor konnte den Entwurf nicht anlegen. Bitte versuchen Sie es noch einmal."))
    }
}
