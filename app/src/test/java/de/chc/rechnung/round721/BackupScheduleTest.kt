package de.chc.rechnung.round721

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.backup.BackupConfig.Frequency
import de.chc.rechnung.domain.backup.BackupScheduler
import de.chc.rechnung.domain.backup.BackupService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/** Build 721: backup schedule "gegen X Uhr", missed-run rule and manual/automatic labels (test findings #4, #5, D-10). */
@RunWith(AndroidJUnit4::class)
class BackupScheduleTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun ms(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()

    @Test fun nextRunDaily() {
        val now = LocalDateTime.of(2026, 12, 7, 10, 0)
        assertEquals(LocalDateTime.of(2026, 12, 7, 21, 0), BackupScheduler.nextRun(Frequency.DAILY, 21, 5, now))
        assertEquals(LocalDateTime.of(2026, 12, 8, 21, 0), BackupScheduler.nextRun(Frequency.DAILY, 21, 5, now.withHour(21)))
        assertEquals(LocalDateTime.of(2026, 12, 8, 21, 0), BackupScheduler.nextRun(Frequency.AFTER_INVOICE, 21, 5, now.withHour(22)))
    }

    @Test fun nextRunWeekly() {
        // 07.12.2026 is a Monday; weekday 5 = Friday.
        val mon = LocalDateTime.of(2026, 12, 7, 10, 0)
        assertEquals(LocalDateTime.of(2026, 12, 11, 21, 0), BackupScheduler.nextRun(Frequency.WEEKLY, 21, 5, mon))
        assertEquals(LocalDateTime.of(2026, 12, 14, 21, 0), BackupScheduler.nextRun(Frequency.WEEKLY, 21, 1, mon.withHour(21)))
    }

    @Test fun overdueDaily() {
        val since = ms(LocalDateTime.of(2026, 12, 1, 12, 0))
        val now = LocalDateTime.of(2026, 12, 7, 10, 0)
        // Ran yesterday at 21:20 → fine.
        assertFalse(BackupScheduler.isOverdue(Frequency.DAILY, 21, 5, ms(LocalDateTime.of(2026, 12, 6, 21, 20)), since, ms(now), zone))
        // Last run the day before yesterday → the run of 06.12. 21:00 is missed (more than 12 h ago).
        assertTrue(BackupScheduler.isOverdue(Frequency.DAILY, 21, 5, ms(LocalDateTime.of(2026, 12, 5, 21, 10)), since, ms(now), zone))
        // Within the grace period: at 07.12. 08:00 the run of 06.12. 21:00 is only 11 h ago.
        assertFalse(BackupScheduler.isOverdue(Frequency.DAILY, 21, 5, ms(LocalDateTime.of(2026, 12, 5, 21, 10)), since, ms(now.withHour(8)), zone))
    }

    @Test fun noWarningBeforeTheScheduleExisted() {
        val now = LocalDateTime.of(2026, 12, 7, 10, 0)
        val since = ms(LocalDateTime.of(2026, 12, 6, 23, 0)) // set after the last planned time
        assertFalse(BackupScheduler.isOverdue(Frequency.DAILY, 21, 5, 0, since, ms(now), zone))
    }

    @Test fun overdueWeekly() {
        val since = ms(LocalDateTime.of(2026, 11, 1, 12, 0))
        // Friday run 04.12. 21:00; on Monday 07.12. a run on Saturday counts, one from the week before does not.
        val now = ms(LocalDateTime.of(2026, 12, 7, 10, 0))
        assertFalse(BackupScheduler.isOverdue(Frequency.WEEKLY, 21, 5, ms(LocalDateTime.of(2026, 12, 5, 9, 0)), since, now, zone))
        assertTrue(BackupScheduler.isOverdue(Frequency.WEEKLY, 21, 5, ms(LocalDateTime.of(2026, 11, 28, 9, 0)), since, now, zone))
    }

    @Test fun fileNamesAndLabels() {
        val t = LocalDateTime.of(2026, 12, 7, 9, 30)
        val manual = BackupService.fileName(encrypted = false, now = t, manual = true)
        val auto = BackupService.fileName(encrypted = true, now = t, manual = false)
        assertTrue(manual.startsWith(BackupService.FILE_PREFIX) && manual.endsWith("_manuell.zip"))
        assertTrue(auto.endsWith("_auto.rabk"))
        assertEquals("Manuelle Sicherung", BackupService.label(manual))
        assertEquals("Automatische Sicherung", BackupService.label(auto))
        assertEquals("Sicherung", BackupService.label(BackupService.fileName(encrypted = false, now = t)))
        assertEquals("Sicherheitskopie vor Wiederherstellung", BackupService.label(BackupService.SAFETY_PREFIX + "x.zip"))
        // Name order = time order, with or without marker.
        assertTrue(BackupService.fileName(false, t.plusMinutes(1), true) > auto)
    }
}
