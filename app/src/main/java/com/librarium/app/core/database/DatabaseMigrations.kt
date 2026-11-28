package com.librarium.app.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Explicit migrations. Destructive migrations are never allowed for user data. */
object DatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `catalogue_cache` (
                    `provider` TEXT NOT NULL,
                    `queryKey` TEXT NOT NULL,
                    `page` INTEGER NOT NULL,
                    `payload` TEXT NOT NULL,
                    `fetchedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`provider`, `queryKey`, `page`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_catalogue_cache_fetchedAt` ON `catalogue_cache` (`fetchedAt`)",
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `series` ADD COLUMN `provider` TEXT")
            db.execSQL("ALTER TABLE `series` ADD COLUMN `externalId` TEXT")
            db.execSQL(
                "ALTER TABLE `series` ADD COLUMN `syncStatus` TEXT NOT NULL DEFAULT 'NOT_LOADED'",
            )
            db.execSQL("ALTER TABLE `series` ADD COLUMN `lastSyncedAt` INTEGER")
            db.execSQL("ALTER TABLE `series` ADD COLUMN `lastSyncAttemptAt` INTEGER")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_series_provider_externalId` ON `series` (`provider`, `externalId`)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `series_catalogue_items` (
                    `id` TEXT NOT NULL,
                    `seriesId` TEXT NOT NULL,
                    `provider` TEXT NOT NULL,
                    `externalId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `originalTitle` TEXT,
                    `altTitles` TEXT,
                    `authors` TEXT NOT NULL,
                    `position` REAL,
                    `positionLabel` TEXT,
                    `year` INTEGER,
                    `description` TEXT,
                    `imageUrl` TEXT,
                    `coverId` TEXT,
                    `workId` TEXT,
                    `status` TEXT NOT NULL,
                    `lastUpdatedAt` INTEGER NOT NULL,
                    `lastAttemptAt` INTEGER,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`seriesId`) REFERENCES `series`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`workId`) REFERENCES `works`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`coverId`) REFERENCES `covers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_series_catalogue_items_seriesId_provider_externalId` ON `series_catalogue_items` (`seriesId`, `provider`, `externalId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_series_catalogue_items_workId` ON `series_catalogue_items` (`workId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_series_catalogue_items_coverId` ON `series_catalogue_items` (`coverId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_series_catalogue_items_provider_externalId` ON `series_catalogue_items` (`provider`, `externalId`)",
            )
        }
    }
}
