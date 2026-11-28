package com.librarium.app.core.di

import com.librarium.app.data.repository.BackupRepositoryImpl
import com.librarium.app.data.repository.CatalogueRepositoryImpl
import com.librarium.app.data.repository.CollectionRepositoryImpl
import com.librarium.app.data.repository.ReadingRepositoryImpl
import com.librarium.app.data.repository.SeriesRepositoryImpl
import com.librarium.app.data.repository.StatisticsRepositoryImpl
import com.librarium.app.data.repository.WorkRepositoryImpl
import com.librarium.app.domain.repository.BackupRepository
import com.librarium.app.domain.repository.CatalogueRepository
import com.librarium.app.domain.repository.CollectionRepository
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.SeriesRepository
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.repository.WorkRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWorkRepository(impl: WorkRepositoryImpl): WorkRepository

    @Binds
    @Singleton
    abstract fun bindSeriesRepository(impl: SeriesRepositoryImpl): SeriesRepository

    @Binds
    @Singleton
    abstract fun bindCollectionRepository(impl: CollectionRepositoryImpl): CollectionRepository

    @Binds
    @Singleton
    abstract fun bindReadingRepository(impl: ReadingRepositoryImpl): ReadingRepository

    @Binds
    @Singleton
    abstract fun bindStatisticsRepository(impl: StatisticsRepositoryImpl): StatisticsRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    @Singleton
    abstract fun bindCatalogueRepository(impl: CatalogueRepositoryImpl): CatalogueRepository
}
