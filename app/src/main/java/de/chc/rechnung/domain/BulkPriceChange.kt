package de.chc.rechnung.domain

import de.chc.rechnung.ui.components.counted
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Product
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 0.9.10 (F12): "Alle Preise ändern" - season price change in one go.
 *
 * The change is computed on the price the user sees: net for a Kleinunternehmer,
 * the gross end price otherwise (the same basis as the price tables' default
 * "Brutto (Endpreis)" entry). + % gives the same result on either basis; + € per
 * unit does not, which is why the basis matters. The new shown price is rounded
 * to cents and converted back to the stored net price.
 *
 * Only catalogue prices change. Invoices, offers and orders keep their own copy
 * of every line, so nothing already written changes. 730 (R9): recurring invoices
 * are listed in the preview; the ones the user ticks take over the new price for
 * their lines linked to a changed product (their future drafts then use it).
 * Products priced 0,00 € (e.g. "Lieferung bis 10 km (frei)") are left alone, and
 * so is any product whose new price would be 0,00 € or less.
 */
object BulkPriceChange {

    enum class Mode { PERCENT, AMOUNT }

    /** What to change: all products, one price table, one Warengruppe, or products without one. */
    sealed class Scope {
        abstract val label: String
        data object All : Scope() { override val label = "Alle Artikel" }
        data class Table(val groupId: Long, val name: String) : Scope() { override val label = "Preistabelle „$name“" }
        data class Group(val name: String) : Scope() { override val label = "Warengruppe „$name“" }
        data object NoGroup : Scope() { override val label = "Ohne Warengruppe" }
    }

    data class Change(val product: Product, val oldShown: BigDecimal, val newShown: BigDecimal, val newNet: Double, val skipped: Boolean) {
        val changes get() = !skipped && newShown.compareTo(oldShown) != 0
    }

    /** [tableOf] maps a product id to its price table's id, for products that are a table cell. */
    fun select(products: List<Product>, scope: Scope, tableOf: Map<Long, Long>): List<Product> = when (scope) {
        Scope.All -> products
        is Scope.Table -> products.filter { tableOf[it.id] == scope.groupId }
        is Scope.Group -> products.filter { it.catalogGroup.trim().equals(scope.name, ignoreCase = true) && it.id !in tableOf }
        Scope.NoGroup -> products.filter { it.catalogGroup.isBlank() && it.id !in tableOf }
    }

    fun compute(products: List<Product>, mode: Mode, value: BigDecimal, kleinunternehmer: Boolean): List<Change> =
        products.sortedBy { it.name.lowercase() }.map { p ->
            val net = BigDecimal.valueOf(p.defaultUnitPriceNet)
            val old = if (kleinunternehmer) net.setScale(2, RoundingMode.HALF_UP)
                else TaxCalculator.grossFromNet(net, p.defaultTaxRate, kleinunternehmer = false)
            val raw = when (mode) {
                Mode.PERCENT -> old * (BigDecimal("100") + value).divide(BigDecimal("100"), 10, RoundingMode.HALF_UP)
                Mode.AMOUNT -> old + value
            }.setScale(2, RoundingMode.HALF_UP)
            val skipped = old.signum() <= 0 || raw.signum() <= 0
            val newNet = when {
                skipped -> p.defaultUnitPriceNet
                kleinunternehmer -> raw.toDouble()
                else -> TaxCalculator.unitNetFromGross(raw, p.defaultTaxRate, kleinunternehmer = false).toDouble()
            }
            Change(p, old, if (skipped) old else raw, newNet, skipped)
        }

    /**
     * 730: a recurring invoice with lines linked to a changed product. [ownPrice] = at least one such line does not
     * carry the old catalogue price (a contract price) – such plans start unticked.
     */
    /**
     * 773 (A5): how many of the [products] have a price that was typed in their form but never saved. The change does not touch that
     * input; the user should know it is there, as he may still save it. Without the form's start (kept by 772) the stored price counts.
     */
    suspend fun typedButNotSaved(app: RechnungApp, products: List<Product>): Int = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val kept = de.chc.rechnung.ui.components.Unfinished
        val byId = products.associateBy { it.id }
        kept.list(app, "product").mapNotNull { slot ->
            val p = byId[slot.recordId] ?: return@mapNotNull null
            val typed = Amounts.parse(kept.entered(slot, "priceText") as? String ?: return@mapNotNull null) ?: return@mapNotNull null
            val before = ((kept.entered(slot, "startInForm") as? Map<*, *>)?.get("price") as? String)?.substringBefore(' ')?.toDoubleOrNull() ?: p.defaultUnitPriceNet
            p.id.takeIf { kotlin.math.abs(typed - before) >= 0.0001 }
        }.distinct().size
    }

    data class PlanImpact(
        val plan: de.chc.rechnung.data.RecurringInvoice,
        val lines: List<Pair<de.chc.rechnung.data.RecurringInvoiceLine, Double>>,
        val ownPrice: Boolean
    )

    suspend fun recurringImpact(app: RechnungApp, changes: List<Change>): List<PlanImpact> {
        val byProduct = changes.filter { it.changes }.associateBy { it.product.id }
        if (byProduct.isEmpty()) return emptyList()
        val dao = app.database.recurringInvoiceDao()
        val lines = dao.getAllLines().filter { it.sourceProductId != null && it.sourceProductId in byProduct }
        return lines.groupBy { it.recurringId }.mapNotNull { (planId, ls) ->
            val plan = dao.getById(planId)?.takeIf { it.active } ?: return@mapNotNull null
            val pairs = ls.map { l -> l to byProduct.getValue(l.sourceProductId!!).newNet }
            val own = ls.any { l -> kotlin.math.abs(l.unitPriceNet - byProduct.getValue(l.sourceProductId!!).product.defaultUnitPriceNet) > 0.004 }
            PlanImpact(plan, pairs, own)
        }.sortedBy { it.plan.name.lowercase() }
    }

    /** Writes every real change in one transaction and notes it in the export log. Returns the count. */
    suspend fun apply(app: RechnungApp, changes: List<Change>, description: String, plans: List<PlanImpact> = emptyList()): Int {
        val todo = changes.filter { it.changes }
        if (todo.isEmpty()) return 0
        val db = app.database
        db.withTransaction {
            todo.forEach { c ->
                val current = db.productDao().getById(c.product.id) ?: return@forEach
                db.productDao().upsert(current.copy(defaultUnitPriceNet = c.newNet))
            }
            plans.forEach { p -> p.lines.forEach { (line, net) -> db.recurringInvoiceDao().setLinePrice(line.id, net) } }
        }
        ExportLog.record(app, "Preise geändert", "$description: ${todo.size} Artikel" +
            (if (plans.isNotEmpty()) ", ${counted(plans.size, "wiederkehrende Rechnung", "wiederkehrende Rechnungen")}: " + plans.joinToString { it.plan.name } else ""))
        return todo.size
    }
}
