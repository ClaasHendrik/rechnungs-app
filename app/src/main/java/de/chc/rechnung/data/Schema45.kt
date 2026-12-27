package de.chc.rechnung.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** 45: a reminder letter knows the instalments it is about. Additive only; letters from before stay as they are. */
val MIGRATION_44_45 = object : Migration(44, 45) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `firstInstallment` INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `laterAmount` REAL NOT NULL DEFAULT 0")
    }
}
