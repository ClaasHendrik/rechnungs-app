package de.chc.rechnung.zeiten

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** 736: module "Zeiten & Projekte" – tables `projects` and `time_entries`. New tables only, no existing data touched. */
val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(db: SupportSQLiteDatabase) {
        ZEITEN_SQL.forEach { db.execSQL(it) }
    }
}

/** 738: a project can point at the order it carries out (`projects.orderId`, SET NULL). One new column, no data changed. */
val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `projects` ADD COLUMN `orderId` INTEGER DEFAULT NULL REFERENCES `orders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_orderId` ON `projects` (`orderId`)")
    }
}

internal val ZEITEN_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `customerId` INTEGER, `offerId` INTEGER, `siteAddressEnabled` INTEGER NOT NULL, `siteStreet` TEXT NOT NULL, `siteHouseNumber` TEXT NOT NULL, `sitePostalCode` TEXT NOT NULL, `siteCity` TEXT NOT NULL, `notes` TEXT NOT NULL, `closedAt` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`offerId`) REFERENCES `offers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "CREATE INDEX IF NOT EXISTS `index_projects_customerId` ON `projects` (`customerId`)",
    "CREATE INDEX IF NOT EXISTS `index_projects_offerId` ON `projects` (`offerId`)",
    "CREATE TABLE IF NOT EXISTS `time_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `startMinute` INTEGER, `endMinute` INTEGER, `breakMinutes` INTEGER NOT NULL, `minutes` INTEGER NOT NULL, `worker` TEXT NOT NULL, `productId` INTEGER, `activity` TEXT NOT NULL, `hourlyRateNet` REAL NOT NULL, `taxRateType` TEXT NOT NULL, `billable` INTEGER NOT NULL, `description` TEXT NOT NULL, `invoiceId` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "CREATE INDEX IF NOT EXISTS `index_time_entries_projectId` ON `time_entries` (`projectId`)",
    "CREATE INDEX IF NOT EXISTS `index_time_entries_productId` ON `time_entries` (`productId`)",
    "CREATE INDEX IF NOT EXISTS `index_time_entries_invoiceId` ON `time_entries` (`invoiceId`)",
    "CREATE INDEX IF NOT EXISTS `index_time_entries_date` ON `time_entries` (`date`)"
)
