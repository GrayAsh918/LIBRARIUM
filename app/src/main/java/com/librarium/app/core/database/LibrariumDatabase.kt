package com.librarium.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.librarium.app.data.local.Converters
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CatalogueCacheDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CatalogueCacheEntity
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity

@Database(
    entities = [
        CoverEntity::class,
        WorkEntity::class,
        AuthorEntity::class,
        WorkAuthorEntity::class,
        EditionEntity::class,
        SeriesEntity::class,
        SeriesWorkEntity::class,
        SeriesCatalogueItemEntity::class,
        CollectionEntity::class,
        CollectionItemEntity::class,
        ReadingRecordEntity::class,
        ReadingSessionEntity::class,
        ExternalReferenceEntity::class,
        CatalogueCacheEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LibrariumDatabase : RoomDatabase() {
    abstract fun workDao(): WorkDao
    abstract fun authorDao(): AuthorDao
    abstract fun workAuthorDao(): WorkAuthorDao
    abstract fun editionDao(): EditionDao
    abstract fun coverDao(): CoverDao
    abstract fun externalReferenceDao(): ExternalReferenceDao
    abstract fun seriesDao(): SeriesDao
    abstract fun seriesWorkDao(): SeriesWorkDao
    abstract fun seriesCatalogueItemDao(): SeriesCatalogueItemDao
    abstract fun collectionDao(): CollectionDao
    abstract fun collectionItemDao(): CollectionItemDao
    abstract fun readingRecordDao(): ReadingRecordDao
    abstract fun readingSessionDao(): ReadingSessionDao
    abstract fun catalogueCacheDao(): CatalogueCacheDao

    companion object {
        const val DATABASE_NAME = "librarium.db"

        /**
         * Schema changes after v1 must ship an explicit [androidx.room.migration.Migration].
         * Destructive migrations are never allowed for user data.
         */
        val ALL_MIGRATIONS: Array<androidx.room.migration.Migration> = arrayOf(
            DatabaseMigrations.MIGRATION_1_2,
            DatabaseMigrations.MIGRATION_2_3,
        )
    }
}
