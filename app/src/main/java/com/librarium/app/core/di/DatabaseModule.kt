package com.librarium.app.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.time.AndroidTimeProvider
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LibrariumDatabase =
        Room.databaseBuilder(context, LibrariumDatabase::class.java, LibrariumDatabase.DATABASE_NAME)
            .addMigrations(*LibrariumDatabase.ALL_MIGRATIONS)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    @Provides fun workDao(db: LibrariumDatabase): WorkDao = db.workDao()
    @Provides fun authorDao(db: LibrariumDatabase): AuthorDao = db.authorDao()
    @Provides fun workAuthorDao(db: LibrariumDatabase): WorkAuthorDao = db.workAuthorDao()
    @Provides fun editionDao(db: LibrariumDatabase): EditionDao = db.editionDao()
    @Provides fun coverDao(db: LibrariumDatabase): CoverDao = db.coverDao()
    @Provides fun externalReferenceDao(db: LibrariumDatabase): ExternalReferenceDao = db.externalReferenceDao()
    @Provides fun seriesDao(db: LibrariumDatabase): SeriesDao = db.seriesDao()
    @Provides fun seriesWorkDao(db: LibrariumDatabase): SeriesWorkDao = db.seriesWorkDao()
    @Provides fun seriesCatalogueItemDao(db: LibrariumDatabase): com.librarium.app.data.local.dao.SeriesCatalogueItemDao =
        db.seriesCatalogueItemDao()
    @Provides fun collectionDao(db: LibrariumDatabase): CollectionDao = db.collectionDao()
    @Provides fun collectionItemDao(db: LibrariumDatabase): CollectionItemDao = db.collectionItemDao()
    @Provides fun readingRecordDao(db: LibrariumDatabase): ReadingRecordDao = db.readingRecordDao()
    @Provides fun readingSessionDao(db: LibrariumDatabase): ReadingSessionDao = db.readingSessionDao()
    @Provides fun catalogueCacheDao(db: LibrariumDatabase): com.librarium.app.data.local.dao.CatalogueCacheDao =
        db.catalogueCacheDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {
    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: AndroidTimeProvider): TimeProvider
}
