package de.chc.rechnung.verbund

import android.content.Context
import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ZeitenSource
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/**
 * Kontor's live reads of the Zeiten app after the move (Z #38 point 2, #39 (b)): set as [ZeitenSource.live] in
 * RechnungApp.onCreate. Before the move it answers null (ZeitenSource reads Kontor's own tables); after it, the Zeiten
 * app answers; with the Zeiten app missing or silent: empty / 0.
 */
object ZeitenLiveReads {
    /** Test hook (Robolectric has no second app): one call into the Zeiten app, null if it is missing or refuses. */
    @Volatile var call: (Context, String, String?) -> Bundle? = { ctx, method, arg ->
        Verbund.findSibling(ctx, Verbund.ZEITEN_PACKAGES)?.let { Verbund.call(ctx, it, method, arg) }
    }

    fun forApp(app: RechnungApp): ZeitenSource.Live? = if (ZeitenMoved.movedAt(app) == 0L) null else object : ZeitenSource.Live {
        override suspend fun projects(customerId: Long?): List<ZeitenSource.ProjectSummary> = withContext(Dispatchers.IO) {
            val json = runCatching { C.json(call(app, C.ZEITEN_PROJECTS, customerId?.toString())) }.getOrNull()
            C.projects(json).map { p ->
                ZeitenSource.ProjectSummary(
                    Project(id = p.id, name = p.name, customerId = p.customerId, offerId = p.offerId, orderId = p.orderId,
                        closedAt = p.closedAt?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: if (p.closed) LocalDate.now() else null,
                        createdAt = p.createdAt),
                    Zeiten.Totals(p.minutes, p.billableOpenMinutes, p.billableOpenNet.toDoubleOrNull() ?: 0.0, p.billedMinutes, p.internalMinutes),
                )
            }
        }

        override suspend fun openMinutes(): Int = withContext(Dispatchers.IO) {
            C.openMinutes(runCatching { C.json(call(app, C.ZEITEN_OPEN_MINUTES, null)) }.getOrNull())
        }
    }
}
