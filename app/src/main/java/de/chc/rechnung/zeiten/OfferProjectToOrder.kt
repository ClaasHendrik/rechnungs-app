package de.chc.rechnung.zeiten

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.LinkOfferProjectToOrder

/**
 * The Zeiten side of [LinkOfferProjectToOrder]: when an offer becomes an order, its project joins the order, so the
 * order's hours are billed by the order and the project bills only extra hours. Only a project that has no order yet
 * and no billed hours moves. Nothing moves once Zeiten lives in its own app (Kontor's copy is read-only then).
 */
class OfferProjectToOrderLink(private val db: AppDatabase, private val zeitenMoved: () -> Boolean) : LinkOfferProjectToOrder {
    override suspend fun candidate(offerId: Long): String? = eligible(offerId)?.name

    override suspend fun link(offerId: Long, orderId: Long) {
        val project = eligible(offerId) ?: return
        db.projectDao().upsert(project.copy(orderId = orderId))
    }

    private suspend fun eligible(offerId: Long): Project? {
        if (zeitenMoved()) return null
        val project = db.projectDao().forOffer(offerId) ?: return null
        if (project.orderId != null) return null
        return project.takeUnless { db.timeEntryDao().forProject(project.id).any { it.isBilled } }
    }
}
