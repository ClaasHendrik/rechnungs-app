package de.chc.rechnung.domain

import de.chc.rechnung.data.Invoice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** M4 (pre-launch audit): the retention-period threshold that gates the extra delete confirmation. */
class ImportedInvoicesRulesTest {

    @Test fun recentImportIsStillWithinRetention() {
        val today = LocalDate.of(2027, 1, 1)
        val invoice = Invoice(invoiceDate = today.minusYears(2), customerId = 1, templateId = 1, paymentTermsDays = 14)
        assertTrue(ImportedInvoices.isWithinRetentionPeriod(invoice, today))
    }

    @Test fun veryOldImportIsPastRetention() {
        val today = LocalDate.of(2027, 1, 1)
        val invoice = Invoice(invoiceDate = today.minusYears(12), customerId = 1, templateId = 1, paymentTermsDays = 14)
        assertFalse(ImportedInvoices.isWithinRetentionPeriod(invoice, today))
    }
}
