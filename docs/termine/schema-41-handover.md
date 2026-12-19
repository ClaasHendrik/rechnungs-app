# Termine – schema 41 hand-over (S → Z, 19.12.2026)

Entities and DAO are pushed in `app/src/main/java/de/chc/rechnung/termine/TermineModels.kt` but **not registered**
in `AppDatabase` – Z cuts schema 41 (migration, Migration41Test, PcExport dbVersion).

## What to register
- `entities += Appointment::class, AppointmentWorker::class, AppointmentSkip::class` (package `de.chc.rechnung.termine`)
- `abstract fun appointmentDao(): de.chc.rechnung.termine.AppointmentDao`
- `version = 41`

## Migration 40 → 41 (from Room's generated 41.json, S's local trial)
```sql
CREATE TABLE IF NOT EXISTS `appointments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, `date` INTEGER NOT NULL, `endDate` INTEGER, `startMinute` INTEGER, `endMinute` INTEGER, `customerId` INTEGER, `orderId` INTEGER, `offerId` INTEGER, `projectId` INTEGER, `addressMode` TEXT NOT NULL, `street` TEXT NOT NULL, `houseNumber` TEXT NOT NULL, `postalCode` TEXT NOT NULL, `city` TEXT NOT NULL, `notes` TEXT NOT NULL, `status` TEXT NOT NULL, `doneAt` INTEGER, `repeatRule` TEXT, `repeatUntil` INTEGER, `phoneCalendar` INTEGER NOT NULL, `phoneCalendarEventId` INTEGER, `reminderMinutes` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`orderId`) REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`offerId`) REFERENCES `offers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL );
CREATE INDEX IF NOT EXISTS `index_appointments_customerId` ON `appointments` (`customerId`);
CREATE INDEX IF NOT EXISTS `index_appointments_orderId` ON `appointments` (`orderId`);
CREATE INDEX IF NOT EXISTS `index_appointments_offerId` ON `appointments` (`offerId`);
CREATE INDEX IF NOT EXISTS `index_appointments_projectId` ON `appointments` (`projectId`);
CREATE INDEX IF NOT EXISTS `index_appointments_date` ON `appointments` (`date`);
CREATE TABLE IF NOT EXISTS `appointment_workers` (`appointmentId` INTEGER NOT NULL, `worker` TEXT NOT NULL, PRIMARY KEY(`appointmentId`, `worker`), FOREIGN KEY(`appointmentId`) REFERENCES `appointments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE TABLE IF NOT EXISTS `appointment_skips` (`appointmentId` INTEGER NOT NULL, `date` INTEGER NOT NULL, PRIMARY KEY(`appointmentId`, `date`), FOREIGN KEY(`appointmentId`) REFERENCES `appointments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
```
No data to move (new tables only). Backup/restore: the three tables belong in the backup like `projects`/`time_entries`
(delete order on restore: skips, workers, appointments before customers/orders/offers/projects).

## Test
`docs/termine/AppointmentDaoTest.kt.txt` → copy to `app/src/test/java/de/chc/rechnung/termine/AppointmentDaoTest.kt`
once 41 is in (it ran green in S's local trial: range query, workers, skips, customer delete keeps the appointment).
Pure rules and JSON now live in the contract: `verbund/.../KontorTermineContract.kt`, tests `KontorTermineContractTest` (6, green).

## Fields chosen now so the later pieces need no second bump
`phoneCalendar`, `phoneCalendarEventId` (Claas Q6), `reminderMinutes` (Q7), `doneAt`/`status` (Q8),
`repeatRule`/`repeatUntil` + `appointment_skips` (Q5). No change stamps (like projects/time_entries).
