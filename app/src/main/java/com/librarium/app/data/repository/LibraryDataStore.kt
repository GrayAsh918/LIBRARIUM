package com.librarium.app.data.repository

import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** Snapshot models shared by repositories that need to join several tables. */
data class CoreData(
    val works: List<WorkEntity>,
    val authors: List<AuthorEntity>,
    val workAuthors: List<WorkAuthorEntity>,
    val covers: List<com.librarium.app.data.local.entity.CoverEntity> = emptyList(),
)

data class GroupingData(
    val series: List<SeriesEntity>,
    val seriesWorks: List<SeriesWorkEntity>,
    val seriesCatalogueItems: List<SeriesCatalogueItemEntity> = emptyList(),
    val collections: List<CollectionEntity>,
    val collectionItems: List<CollectionItemEntity>,
)

data class ReadingData(
    val records: List<ReadingRecordEntity>,
    val sessions: List<ReadingSessionEntity>,
)

/**
 * Single place that observes the whole local library. Room stays the only source of truth;
 * joins are performed in memory so the same snapshot is reused by library, grouping and
 * statistics repositories.
 */
@Singleton
class LibraryDataStore @Inject constructor(
    workDao: WorkDao,
    authorDao: AuthorDao,
    workAuthorDao: WorkAuthorDao,
    seriesDao: SeriesDao,
    seriesWorkDao: SeriesWorkDao,
    seriesCatalogueItemDao: SeriesCatalogueItemDao,
    collectionDao: CollectionDao,
    collectionItemDao: CollectionItemDao,
    readingRecordDao: ReadingRecordDao,
    readingSessionDao: ReadingSessionDao,
    editionDao: EditionDao,
    private val coverDao: com.librarium.app.data.local.dao.CoverDao,
) {
    val editions: Flow<List<com.librarium.app.data.local.entity.EditionEntity>> = editionDao.observeAll()

    val core: Flow<CoreData> = combine(
        workDao.observeAll(),
        authorDao.observeAll(),
        workAuthorDao.observeAll(),
        coverDao.observeAll(),
    ) { works, authors, workAuthors, covers -> CoreData(works, authors, workAuthors, covers) }

    val groupings: Flow<GroupingData> = combine(
        seriesDao.observeAll(),
        seriesWorkDao.observeAll(),
        seriesCatalogueItemDao.observeAll(),
        collectionDao.observeAll(),
        collectionItemDao.observeAll(),
    ) { series, seriesWorks, seriesCatalogueItems, collections, collectionItems ->
        GroupingData(series, seriesWorks, seriesCatalogueItems, collections, collectionItems)
    }

    val reading: Flow<ReadingData> = combine(
        readingRecordDao.observeAll(),
        readingSessionDao.observeAll(),
    ) { records, sessions -> ReadingData(records, sessions) }
}
