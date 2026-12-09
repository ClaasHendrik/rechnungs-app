/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Restoring a backup made before go-live replaces all settings with the backup's — it must not
 * also drop the go-live flag, or "Übungsdaten löschen" would come back and reset the number
 * counter to 001 after real invoices had already gone out.
 */
@RunWith(AndroidJUnit4::class)
class EchtstartSurvivesRestoringAnOlderBackupTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun restoringAPreGoLiveBackupKeepsPracticeDataDeleteRefused() = runBlocking {
        GuideSeed.base(app)
        val preGoLive = BackupService.collect(app)

        val real = de.chc.rechnung.data.Customer(customerNumber = "20001", name = "Mustermann GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345", city = "Musterstadt")
        app.database.customerDao().upsert(real)
        val realId = app.database.customerDao().getByNumber("20001")!!.id
        app.invoiceRepository.finalize(GuideSeed.draft(app, realId))
        assertTrue(app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG))

        BackupService.restore(app, preGoLive)

        assertTrue("go-live flag lost on restore", app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG))
        val result = PracticeData.delete(app)
        assertTrue(result.toString(), result is PracticeData.Result.Refused)
    }
}
