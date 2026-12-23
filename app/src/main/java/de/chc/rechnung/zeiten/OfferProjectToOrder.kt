package de.chc.rechnung.zeiten

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.LinkOfferProjectToOrder
import de.chc.rechnung.domain.MoveOrderProject

/**
 * The Zeiten side of [LinkOfferProjectToOrder]: when an offer becomes an order, its project joins the order, so the
 * order's hours are billed by the order and the project bills only extra hours. Only a project that has no order yet
 * and no billed hours moves. Nothing moves once Zeiten lives in its own app (Kontor's copy is read-only then).
 */
class OfferProjectToOrderLink(private val db: AppDatabase, private val zeitenMoved: () -> Boolean) : LinkOfferProjectToOrder {
    override suspend fun candidate(offerId: Long): String? = eligible(offerId)?.name

    override suspend fun withBilledHours(offerId: Long): String? =
        db.projectDao().forOffer(offerId)?.takeIf { hasBilledHours(it.id) }?.name

    override suspend fun link(offerId: Long, orderId: Long) {
        val project = eligible(offerId) ?: return
        db.projectDao().upsert(project.copy(orderId = orderId))
    }

    private suspend fun eligible(offerId: Long): Project? {
        if (zeitenMoved()) return null
        val project = db.projectDao().forOffer(offerId) ?: return null
        if (project.orderId != null) return null
        return project.takeUnless { hasBilledHours(it.id) }
    }

    private suspend fun hasBilledHours(projectId: Long) = db.timeEntryDao().forProject(projectId).any { it.isBilled }
}

/** The Zeiten side of [MoveOrderProject]: a cancelled order's project goes on with the copy. */
class OrderProjectMove(private val db: AppDatabase, private val zeitenMoved: () -> Boolean) : MoveOrderProject {
    override suspend fun move(fromOrderId: Long, toOrderId: Long) {
        if (zeitenMoved()) return
        db.projectDao().getAll().filter { it.orderId == fromOrderId }.forEach { db.projectDao().upsert(it.copy(orderId = toOrderId)) }
    }
}

/** The project table as the Zeiten app sees it through the Verbund: an offer that became an order leads to the order. */
class OfferAwareProjectDao(private val db: AppDatabase, private val dao: ProjectDao = db.projectDao()) : ProjectDao by dao {
    override suspend fun forOffer(offerId: Long): Project? = Zeiten.existingProjectForOffer(db, offerId)

    override suspend fun upsert(project: Project): Long = dao.upsert(Zeiten.withOfferOrder(db, project))
}
