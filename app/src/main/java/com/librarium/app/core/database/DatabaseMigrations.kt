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
}
