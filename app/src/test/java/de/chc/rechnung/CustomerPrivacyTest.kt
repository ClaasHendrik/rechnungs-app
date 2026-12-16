/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.CustomerPrivacy
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 0.9.4: erasure request — contact data cleared, address kept, issued invoice unchanged. */
@RunWith(AndroidJUnit4::class)
class CustomerPrivacyTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun anonymise(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(email = "maria@example.com", phone = "0123", notes = "TEST Notiz"))
        val inv = GuideSeed.draft(app, c)
        app.invoiceRepository.finalize(inv)
        val before = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, inv)!!.second.customer
        CustomerPrivacy.anonymise(app, c)
        val after = app.database.customerDao().getById(c)!!
        assertEquals(listOf("", "", ""), listOf(after.email, after.phone, after.notes))
        assertEquals(GuideSeed.TEST_MARIA.street, after.street)
        assertEquals(before, de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, inv)!!.second.customer)
    }
}
