package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.backup.BackupData
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.data.local.dao.AuthorDao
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
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.model.isTerminal
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes a validated backup payload into the database after identifiers have been remapped,
 * so a merge never overwrites existing user data.
 */
@Singleton
class BackupInserter @Inject constructor(
    private val db: LibrariumDatabase,
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val workAuthorDao: WorkAuthorDao,
    private val editionDao: EditionDao,
    private val coverDao: CoverDao,
    private val externalReferenceDao: ExternalReferenceDao,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val seriesCatalogueItemDao: SeriesCatalogueItemDao,
    private val collectionDao: CollectionDao,
    private val collectionItemDao: CollectionItemDao,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
) {

    suspend fun insert(
        data: BackupData,
        maps: RestoreMaps,
        newCovers: List<CoverEntity>,
        mode: ImportMode,
    ) = db.withTransaction {
        if (mode == ImportMode.REPLACE) clearAll()
        newCovers.forEach { coverDao.upsert(it) }

        data.works.forEach { work ->
            val newId = maps.works[work.id] ?: return@forEach
            workDao.upsert(work.copy(id = newId, coverId = work.coverId?.let { maps.covers[it] }))
        }

        data.authors.forEach { author ->
            val newId = maps.authors[author.id] ?: return@forEach
            authorDao.upsert(author.copy(id = newId))
        }

        data.workAuthors
            .distinctBy { (maps.works[it.workId] ?: it.workId) to (maps.authors[it.authorId] ?: it.authorId) }
            .forEach { link ->
                val workId = maps.works[link.workId] ?: return@forEach
                val authorId = maps.authors[link.authorId] ?: return@forEach
                workAuthorDao.upsert(link.copy(workId = workId, authorId = authorId))
            }

        data.editions.forEach { edition ->
            val newId = maps.editions[edition.id] ?: return@forEach
            val workId = maps.works[edition.workId] ?: return@forEach
            editionDao.upsert(edition.copy(id = newId, workId = workId))
        }


        data.series.forEach { series ->
            val newId = maps.series[series.id] ?: return@forEach
            val existing = if (mode == ImportMode.MERGE) seriesDao.getById(newId) else null
            seriesDao.upsert(
                if (existing != null) {
                    series.copy(
                        id = newId,
                        coverId = series.coverId?.let { maps.covers[it] } ?: existing.coverId,
                        provider = series.provider ?: existing.provider,
                        externalId = series.externalId ?: existing.externalId,
                        syncStatus = if (series.syncStatus == SeriesSyncStatus.NOT_LOADED) {
                            existing.syncStatus
                        } else {
                            series.syncStatus
                        },
                        lastSyncedAt = series.lastSyncedAt ?: existing.lastSyncedAt,
                        lastSyncAttemptAt = series.lastSyncAttemptAt ?: existing.lastSyncAttemptAt,
                    )
                } else {
                    series.copy(id = newId, coverId = series.coverId?.let { maps.covers[it] })
                },
            )
        }

        data.seriesWorks.forEach { link ->
            val seriesId = maps.series[link.seriesId] ?: return@forEach
            val workId = maps.works[link.workId] ?: return@forEach
            seriesWorkDao.upsert(link.copy(seriesId = seriesId, workId = workId))
        }

        data.seriesCatalogueItems.forEach { item ->
            val seriesId = maps.series[item.seriesId] ?: return@forEach
            val newId = maps.catalogueItems[item.id] ?: item.id
            val existing = if (mode == ImportMode.MERGE) seriesCatalogueItemDao.getById(newId) else null
            seriesCatalogueItemDao.upsert(
                item.copy(
                    id = newId,
                    seriesId = seriesId,
                    workId = item.workId?.let { maps.works[it] } ?: existing?.workId,
                    coverId = item.coverId?.let { maps.covers[it] } ?: existing?.coverId,
                ),
            )
        }

        data.collections.forEach { collection ->
            val newId = maps.collections[collection.id] ?: return@forEach
            collectionDao.upsert(
                collection.copy(id = newId, coverId = collection.coverId?.let { maps.covers[it] }),
            )
        }

        data.collectionItems.forEach { item ->
            val collectionId = maps.collections[item.collectionId] ?: return@forEach
            val workId = maps.works[item.workId] ?: return@forEach
            collectionItemDao.upsert(item.copy(collectionId = collectionId, workId = workId))
        }

        data.readingRecords.forEach { record ->
            val newId = maps.records[record.id] ?: return@forEach
            val workId = maps.works[record.workId] ?: return@forEach
            recordDao.upsert(
                record.copy(
                    id = newId,
                    workId = workId,
                    editionId = record.editionId?.let { maps.editions[it] },
                    activeKey = if (record.status.isTerminal) null else workId,
                ),
            )
        }

        data.readingSessions.forEach { session ->
            val recordId = maps.records[session.readingRecordId] ?: return@forEach
            val newId = maps.sessions[session.id] ?: return@forEach
            sessionDao.upsert(session.copy(id = newId, readingRecordId = recordId, openTimerKey = null))
        }

        data.externalReferences.forEach { reference ->
            val workId = maps.works[reference.workId] ?: return@forEach
            if (externalReferenceDao.find(reference.provider, reference.externalId) == null) {
                externalReferenceDao.upsert(
                    reference.copy(workId = workId, editionId = reference.editionId?.let { maps.editions[it] }),
                )
            }
        }
    }

    private suspend fun clearAll() {
        sessionDao.deleteAll()
        recordDao.deleteAll()
        collectionItemDao.deleteAll()
        collectionDao.deleteAll()
        seriesCatalogueItemDao.deleteAll()
        seriesWorkDao.deleteAll()
        seriesDao.deleteAll()
        externalReferenceDao.deleteAll()
        workAuthorDao.deleteAll()
        editionDao.deleteAll()
        workDao.deleteAll()
        authorDao.deleteAll()
        coverDao.deleteAll()
    }
}

data class RestoreMaps(
    val covers: Map<String, String>,
    val works: Map<String, String>,
    val authors: Map<String, String>,
    val editions: Map<String, String>,
    val series: Map<String, String>,
    val collections: Map<String, String>,
    val records: Map<String, String>,
    val sessions: Map<String, String>,
    val catalogueItems: Map<String, String> = emptyMap(),
)
