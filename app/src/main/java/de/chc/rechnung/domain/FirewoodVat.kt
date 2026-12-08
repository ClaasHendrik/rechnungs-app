package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first

/**
 * 0.9.10 (F14, Claas's option b): firewood ([PriceMatrixGroups.ensureBrennholz]) and the four
 * delivery zones ([Lieferzonen]) are preset to 7 %. That stays the default. A user who charges
 * VAT (not § 19) is asked once to confirm it or switch everything to 19 % - a wrong VAT preset
 * is the biggest trust risk. Kleinunternehmer are not asked (no VAT on their invoices); if they
 * later switch to regular taxation the question appears then.
 */
object FirewoodVat {
    /** Set once the user confirmed 7 % or switched to 19 %. */
    const val FLAG = "firewood_vat_confirmed_v1"

    /** The firewood price tables (named "Brennholz") and delivery-zone products still at 7 %. */
    data class Affected(val groupIds: List<Long>, val products: List<Product>) {
        val isEmpty get() = groupIds.isEmpty() && products.isEmpty()
    }

    suspend fun affected(db: AppDatabase): Affected {
        val groups = db.priceMatrixGroupDao().getAll()
            .filter { it.name.trim().equals("Brennholz", ignoreCase = true) && it.defaultTaxRate == TaxRateType.REDUCED }
        val products = db.productDao().getAll()
        val cells = groups.flatMap { g ->
            val axes = PriceMatrix.axesFor(db, g) ?: return@flatMap emptyList()
            products.filter { PriceMatrix.keyOf(it, axes) != null }
        }
        val zones = products.filter { it.name in Lieferzonen.ZONES }
        val reduced = (cells + zones).filter { it.defaultTaxRate == TaxRateType.REDUCED }.distinctBy { it.id }
        return Affected(groups.map { it.id }, reduced)
    }

    /** Whether the confirmation card should show. */
    suspend fun needsConfirmation(app: RechnungApp): Boolean {
        val settings = app.settingsRepository.settingsFlow.first()
        if (settings.isKleinunternehmer || app.settingsRepository.isMarked(FLAG)) return false
        return !affected(app.database).isEmpty
    }

    suspend fun confirmReduced(app: RechnungApp) {
        app.settingsRepository.markOnce(FLAG)
        ExportLog.record(app, "Steuersatz Brennholz", "7 % bestätigt")
    }

    /** Switches the firewood tables, their cells and the delivery zones to 19 %. Returns the product count. */
    suspend fun switchToStandard(app: RechnungApp): Int {
        val db = app.database
        val affected = affected(db)
        db.withTransaction {
            affected.groupIds.forEach { id ->
                db.priceMatrixGroupDao().getById(id)?.let { db.priceMatrixGroupDao().upsert(it.copy(defaultTaxRate = TaxRateType.STANDARD)) }
            }
            affected.products.forEach { db.productDao().upsert(it.copy(defaultTaxRate = TaxRateType.STANDARD)) }
        }
        app.settingsRepository.markOnce(FLAG)
        ExportLog.record(app, "Steuersatz Brennholz", "auf 19 % geändert: ${affected.products.size} Artikel")
        return affected.products.size
    }
}
