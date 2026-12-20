package de.chc.rechnung.termine

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Schema 41 (Z for S, 19.12.): the three Termine tables. New tables only, no data moves (docs/termine/schema-41-handover.md). */
val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `appointments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, `date` INTEGER NOT NULL, `endDate` INTEGER, `startMinute` INTEGER, `endMinute` INTEGER, `customerId` INTEGER, `orderId` INTEGER, `offerId` INTEGER, `projectId` INTEGER, `addressMode` TEXT NOT NULL, `street` TEXT NOT NULL, `houseNumber` TEXT NOT NULL, `postalCode` TEXT NOT NULL, `city` TEXT NOT NULL, `notes` TEXT NOT NULL, `status` TEXT NOT NULL, `doneAt` INTEGER, `repeatRule` TEXT, `repeatUntil` INTEGER, `phoneCalendar` INTEGER NOT NULL, `phoneCalendarEventId` INTEGER, `reminderMinutes` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`orderId`) REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`offerId`) REFERENCES `offers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_appointments_customerId` ON `appointments` (`customerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_appointments_orderId` ON `appointments` (`orderId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_appointments_offerId` ON `appointments` (`offerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_appointments_projectId` ON `appointments` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_appointments_date` ON `appointments` (`date`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `appointment_workers` (`appointmentId` INTEGER NOT NULL, `worker` TEXT NOT NULL, PRIMARY KEY(`appointmentId`, `worker`), FOREIGN KEY(`appointmentId`) REFERENCES `appointments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE TABLE IF NOT EXISTS `appointment_skips` (`appointmentId` INTEGER NOT NULL, `date` INTEGER NOT NULL, PRIMARY KEY(`appointmentId`, `date`), FOREIGN KEY(`appointmentId`) REFERENCES `appointments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
    }
}

/** Schema 42 (Z for S, 20.12.): per-date done marks for series, same shape as appointment_skips. New table only. */
val MIGRATION_41_42 = object : Migration(41, 42) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `appointment_dones` (`appointmentId` INTEGER NOT NULL, `date` INTEGER NOT NULL, PRIMARY KEY(`appointmentId`, `date`), FOREIGN KEY(`appointmentId`) REFERENCES `appointments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
    }
}
