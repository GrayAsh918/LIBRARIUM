package com.librarium.app.data.repository

import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.statistics.CollectionItemLink
import com.librarium.app.domain.statistics.LibraryStatistics
import com.librarium.app.domain.statistics.LibraryStatisticsCalculator
import com.librarium.app.domain.statistics.SeriesWorkLink
import com.librarium.app.domain.statistics.StatisticsInput
import com.librarium.app.domain.statistics.WorkAuthorLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatisticsRepositoryImpl @Inject constructor(
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val workAuthorDao: WorkAuthorDao,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val collectionDao: CollectionDao,
    private val collectionItemDao: CollectionItemDao,
    private val time: TimeProvider,
) : StatisticsRepository {

    private data class WorksPart(
        val works: List<com.librarium.app.data.local.entity.WorkEntity>,
        val authors: List<com.librarium.app.data.local.entity.AuthorEntity>,
        val workAuthors: List<com.librarium.app.data.local.entity.WorkAuthorEntity>,
    )

    private data class ReadingPart(
        val records: List<com.librarium.app.data.local.entity.ReadingRecordEntity>,
        val sessions: List<com.librarium.app.data.local.entity.ReadingSessionEntity>,
    )

    private data class GroupsPart(
        val series: List<com.librarium.app.data.local.entity.SeriesEntity>,
        val seriesWorks: List<com.librarium.app.data.local.entity.SeriesWorkEntity>,
        val collections: List<com.librarium.app.data.local.entity.CollectionEntity>,
        val collectionItems: List<com.librarium.app.data.local.entity.CollectionItemEntity>,
    )

    override fun observeStatistics(): Flow<LibraryStatistics> {
        val worksPart = combine(
            workDao.observeAll(),
            authorDao.observeAll(),
            workAuthorDao.observeAll(),
        ) { works, authors, workAuthors -> WorksPart(works, authors, workAuthors) }

        val readingPart = combine(
            recordDao.observeAll(),
            sessionDao.observeAll(),
        ) { records, sessions -> ReadingPart(records, sessions) }

        val groupsPart = combine(
            seriesDao.observeAll(),
            seriesWorkDao.observeAll(),
            collectionDao.observeAll(),
            collectionItemDao.observeAll(),
        ) { series, seriesWorks, collections, collectionItems ->
            GroupsPart(series, seriesWorks, collections, collectionItems)
        }

        return combine(worksPart, readingPart, groupsPart) { works, reading, groups ->
            LibraryStatisticsCalculator.calculate(
                input = StatisticsInput(
                    works = works.works.map { it.toDomain() },
                    authors = works.authors.map { it.toDomain() },
                    workAuthors = works.workAuthors.map { WorkAuthorLink(it.workId, it.authorId) },
                    records = reading.records.map { it.toDomain() },
                    sessions = reading.sessions.map { it.toDomain() },
                    series = groups.series.map { it.toDomain() },
                    seriesWorks = groups.seriesWorks.map { SeriesWorkLink(it.seriesId, it.workId) },
                    collections = groups.collections.map { it.toDomain() },
                    collectionItems = groups.collectionItems.map { CollectionItemLink(it.collectionId, it.workId) },
                ),
                today = time.today(),
                fallbackZone = time.currentZone(),
            )
        }
    }
}
