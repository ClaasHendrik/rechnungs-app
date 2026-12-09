package de.chc.rechnung.domain

import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Pure rules of the Angebote module: number format and derived status. */
class OfferRulesTest {

    @Test fun offerNumbersUseTheOwnPrefixAndTheInvoiceScheme() {
        assertEquals("AN-2027-001", OfferNumbers.format(2027, 1))
        assertEquals("AN-2027-B-012", OfferNumbers.format(2027, 12, "B"))
        assertEquals("AN-2027-1000", OfferNumbers.format(2027, 1000))
    }

    @Test fun statusIsDerivedFromNumberDecisionAndValidity() {
        val today = LocalDate.of(2027, 3, 1)
        val draft = Offer(customerId = 1, validUntil = today.plusDays(10))
        assertEquals(OfferStatus.ENTWURF, draft.statusOn(today))

        val open = draft.copy(offerNumber = "AN-2027-001")
        assertEquals(OfferStatus.OFFEN, open.statusOn(today))
        assertEquals(OfferStatus.OFFEN, open.statusOn(today.plusDays(10))) // valid through the last day
        assertEquals(OfferStatus.ABGELAUFEN, open.statusOn(today.plusDays(11)))

        assertEquals(OfferStatus.ANGENOMMEN, open.copy(acceptedAt = today).statusOn(today.plusDays(99)))
        assertEquals(OfferStatus.ABGELEHNT, open.copy(rejectedAt = today).statusOn(today.plusDays(99)))
    }
}
