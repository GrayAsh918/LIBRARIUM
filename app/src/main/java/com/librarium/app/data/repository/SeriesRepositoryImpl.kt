package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.data.mapper.toEntity
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.SeriesCatalogueItem
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesDetails
import com.librarium.app.domain.model.SeriesDraft
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.isOpen
import com.librarium.app.domain.repository.CatalogueRepository
import com.librarium.app.domain.repository.SeriesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeriesRepositoryImpl @Inject constructor(
    private val db: LibrariumDatabase,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val catalogueItemDao: SeriesCatalogueItemDao,
    private val coverDao: CoverDao,
    private val coverStorage: CoverStorage,
    private val dataStore: LibraryDataStore,
    private val catalogueRepository: CatalogueRepository,
    private val synchronizer: SeriesCatalogueSynchronizer,
    private val json: Json,
    private val time: TimeProvider,
) : SeriesRepository {

    override fun observeAll(): Flow<List<Series>> =
        dataStore.groupings.map { data -> data.series.map { it.toDomain() } }

    override fun observeDetails(seriesId: String): Flow<SeriesDetails?> = combine(
        seriesDao.observeById(seriesId),
        dataStore.groupings,
        dataStore.core,
        dataStore.reading,
        coverDao.observeAll(),
    ) { series, groupings, core, reading, covers ->
        series ?: return@combine null
        val worksById = core.works.associateBy { it.id }
        val coversById = covers.associateBy { it.id }
        val links = groupings.seriesWorks
            .filter { it.seriesId == seriesId }
            .sortedWith(compareBy({ it.position ?: Double.MAX_VALUE }, { it.positionLabel.orEmpty() }))
        val members = links.mapNotNull { link ->
            val work = worksById[link.workId] ?: return@mapNotNull null
            GroupMemberBuilder.build(work, core, reading, link.positionLabel)
        }

        val catalogue = groupings.seriesCatalogueItems
            .filter { it.seriesId == seriesId && it.status != SeriesCatalogueStatus.MISSING }
            .sortedWith(compareBy({ it.position ?: Double.MAX_VALUE }, { it.title }))
            .mapNotNull { item -> item.toDomainItem(core, reading, coversById, worksById) }
        val represented = catalogue.mapNotNull { it.workId }.toSet()
        val hiddenWorkIds = groupings.seriesCatalogueItems
            .filter { it.seriesId == seriesId && it.status == SeriesCatalogueStatus.MISSING }
            .mapNotNull { it.workId }
            .toSet()
        val synthetic = links
            .filter { it.workId !in represented && it.workId !in hiddenWorkIds }
            .mapNotNull { link ->
                val work = worksById[link.workId] ?: return@mapNotNull null
                syntheticItem(work, core, reading, coversById, link)
            }
        SeriesDetails(
            series = series.toDomain(),
            cover = seriesCatalogueCover(coversById[series.coverId]),
            members = members,
            catalogueItems = (catalogue + synthetic).sortedBy { it.position ?: Double.MAX_VALUE },
        )
    }

    private fun SeriesCatalogueItemEntity.toDomainItem(
        core: CoreData,
        reading: ReadingData,
        coversById: Map<String, CoverEntity>,
        worksById: Map<String, WorkEntity>,
    ): SeriesCatalogueItem? {
        val work = workId?.let(worksById::get)
        val state = work?.let { readState(it.id, reading) }
        return SeriesCatalogueItem(
            id = id,
            seriesId = seriesId,
            title = work?.title ?: title,
            originalTitle = originalTitle,
            altTitles = decodeAltTitles(altTitles),
            authors = if (work != null) authorNames(work.id, core) else authors,
            position = position,
            positionLabel = positionLabel,
            year = work?.publicationYear ?: year,
            description = work?.description ?: description,
            cover = seriesCatalogueCover(coversById[work?.coverId] ?: coversById[coverId]),
            workId = workId,
            status = status,
            readingStatus = state?.latestStatus,
            readingFormat = state?.latestFormat,
            completed = state?.completed == true,
            activeRecordId = state?.activeRecordId,
            activeSeconds = state?.activeSeconds ?: 0,
        )
    }

    private fun syntheticItem(
        work: WorkEntity,
        core: CoreData,
        reading: ReadingData,
        coversById: Map<String, CoverEntity>,
        link: SeriesWorkEntity,
    ): SeriesCatalogueItem {
        val state = readState(work.id, reading)
        return SeriesCatalogueItem(
            id = "local:${link.seriesId}:${work.id}",
            seriesId = link.seriesId,
            title = work.title,
            originalTitle = null,
            altTitles = emptyList(),
            authors = authorNames(work.id, core),
            position = link.position,
            positionLabel = link.positionLabel,
            year = work.publicationYear,
            description = work.description,
            cover = seriesCatalogueCover(coversById[work.coverId]),
            workId = work.id,
            status = SeriesCatalogueStatus.AVAILABLE,
            readingStatus = state.latestStatus,
            readingFormat = state.latestFormat,
            completed = state.completed,
            activeRecordId = state.activeRecordId,
            activeSeconds = state.activeSeconds,
        )
    }

    private data class ReadState(
        val latestStatus: ReadingStatus?,
        val latestFormat: ReadingFormat?,
        val completed: Boolean,
        val activeRecordId: String?,
        val activeSeconds: Long,
    )

    private fun readState(workId: String, reading: ReadingData): ReadState {
        val records = reading.records.filter { it.workId == workId }
        val latest = records.maxByOrNull { it.updatedAt }
        val active = records.filter { it.status.isOpen }.maxByOrNull { it.updatedAt }
        val ids = records.map { it.id }.toSet()
        return ReadState(
            latestStatus = latest?.status,
            latestFormat = latest?.format,
            completed = records.any { it.status == ReadingStatus.COMPLETED },
            activeRecordId = active?.id,
            activeSeconds = reading.sessions
                .filter { it.readingRecordId in ids && it.state == SessionState.COMPLETED }
                .sumOf { it.durationSeconds },
        )
    }

    private fun authorNames(workId: String, core: CoreData): String {
        val authors = core.authors.associate { it.id to it.displayName }
        return core.workAuthors
            .filter { it.workId == workId }
            .sortedBy { it.position }
            .mapNotNull { authors[it.authorId] }
            .joinToString(", ")
    }

    private fun seriesCatalogueCover(cover: CoverEntity?): com.librarium.app.domain.model.Cover? =
        cover?.toDomain()

    private fun decodeAltTitles(value: String?): List<String> =
        value?.let {
            runCatching { json.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull()
        }.orEmpty()


    override suspend fun save(draft: SeriesDraft): String {
        val name = draft.name.trim()
        if (name.isEmpty()) throw DomainException(DomainError.EMPTY_TITLE)
        val now = time.nowEpochMs()
        val id = draft.id ?: UUID.randomUUID().toString()
        var removedCover: CoverEntity? = null

        db.withTransaction {
            val existing = draft.id?.let { seriesDao.getById(it) }
            if (draft.id != null && existing == null) throw DomainException(DomainError.GROUP_NOT_FOUND)
            var coverId = existing?.coverId
            if (draft.coverDraft != null) {
                val newCoverId = UUID.randomUUID().toString()
                coverDao.upsert(draft.coverDraft.toEntity(newCoverId, now))
                if (existing?.coverId != null) removedCover = coverDao.getById(existing.coverId)
                coverId = newCoverId
            } else if (draft.coverId != null) {
                coverId = draft.coverId
            }
            seriesDao.upsert(
                SeriesEntity(
                    id = id,
                    name = name,
                    description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
                    coverId = coverId,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    provider = existing?.provider,
                    externalId = existing?.externalId,
                    syncStatus = existing?.syncStatus ?: SeriesSyncStatus.NOT_LOADED,
                    lastSyncedAt = existing?.lastSyncedAt,
                    lastSyncAttemptAt = existing?.lastSyncAttemptAt,
                ),
            )
            removedCover?.let { coverDao.deleteById(it.id) }
            coverDao.deleteUnreferenced()
        }
        removedCover?.let { coverStorage.deleteFiles(it.relativePath, it.thumbnailRelativePath) }
        return id
    }

    override suspend fun delete(seriesId: String) {
        val removedCovers = mutableListOf<CoverEntity>()
        db.withTransaction {
            val series = seriesDao.getById(seriesId) ?: return@withTransaction
            series.coverId?.let { coverDao.getById(it) }?.let(removedCovers::add)
            catalogueItemDao.getForSeries(seriesId).forEach { item ->
                item.coverId?.let { coverDao.getById(it) }?.let(removedCovers::add)
            }
            seriesDao.deleteById(seriesId)
            coverDao.deleteUnreferenced()
        }
        removedCovers.distinctBy { it.id }.forEach {
            coverStorage.deleteFiles(it.relativePath, it.thumbnailRelativePath)
        }
    }

    override suspend fun addWork(
        seriesId: String,
        workId: String,
        position: Double?,
        positionLabel: String?,
    ) {
        db.withTransaction {
            seriesDao.getById(seriesId) ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
            val existing = seriesWorkDao.getForWork(workId).any { it.seriesId == seriesId }
            if (existing) throw DomainException(DomainError.DUPLICATE_MEMBERSHIP)
            val nextPosition = position ?: (seriesWorkDao.maxPosition(seriesId) + 1.0)
            seriesWorkDao.insert(
                SeriesWorkEntity(
                    seriesId = seriesId,
                    workId = workId,
                    position = nextPosition,
                    positionLabel = positionLabel?.trim()?.takeIf { it.isNotEmpty() },
                    addedAt = time.nowEpochMs(),
                ),
            )
        }
    }

    override suspend fun removeWork(seriesId: String, workId: String) {
        seriesWorkDao.deleteMember(seriesId, workId)
    }

    override suspend fun reorder(seriesId: String, orderedWorkIds: List<String>) {
        db.withTransaction {
            val current = seriesWorkDao.getForSeries(seriesId).associateBy { it.workId }
            orderedWorkIds.forEachIndexed { index, workId ->
                val member = current[workId] ?: return@forEachIndexed
                seriesWorkDao.update(member.copy(position = index + 1.0))
            }
        }
    }


    override suspend fun refreshCatalogue(seriesId: String) {
        val series = seriesDao.getById(seriesId) ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
        val cycleId = series.externalId
            ?.removePrefix("series:")
            ?.toIntOrNull()
            ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
        synchronizer.schedule(seriesId, cycleId)
    }

    override suspend fun addCatalogueWork(seriesId: String, workId: String) {
        seriesDao.getById(seriesId) ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
        val core = dataStore.core.first()
        val work = core.works.firstOrNull { it.id == workId }
            ?: throw DomainException(DomainError.WORK_NOT_FOUND)
        val now = time.nowEpochMs()
        db.withTransaction {
            val items = catalogueItemDao.getForSeries(seriesId)
            val visible = items.filter { it.status != SeriesCatalogueStatus.MISSING }
            val existing = items.firstOrNull { it.workId == workId }
            val nextPosition = (visible.mapNotNull { it.position }.maxOrNull() ?: 0.0) + 1.0
            if (existing != null) {
                if (existing.status != SeriesCatalogueStatus.MISSING) {
                    throw DomainException(DomainError.DUPLICATE_MEMBERSHIP)
                }
                catalogueItemDao.upsert(
                    existing.copy(
                        title = work.title,
                        authors = authorNames(work.id, core),
                        year = work.publicationYear,
                        description = work.description,
                        coverId = work.coverId,
                        status = SeriesCatalogueStatus.AVAILABLE,
                        position = nextPosition,
                        positionLabel = nextPosition.toInt().toString(),
                        lastUpdatedAt = now,
                        lastAttemptAt = now,
                    ),
                )
            } else {
                catalogueItemDao.upsert(
                    SeriesCatalogueItemEntity(
                        id = UUID.randomUUID().toString(),
                        seriesId = seriesId,
                        provider = ExternalProvider.OTHER,
                        externalId = "local:$workId",
                        title = work.title,
                        authors = authorNames(work.id, core),
                        position = nextPosition,
                        positionLabel = nextPosition.toInt().toString(),
                        year = work.publicationYear,
                        description = work.description,
                        coverId = work.coverId,
                        workId = workId,
                        status = SeriesCatalogueStatus.AVAILABLE,
                        lastUpdatedAt = now,
                        lastAttemptAt = now,
                    ),
                )
            }
            if (seriesWorkDao.getForWork(workId).none { it.seriesId == seriesId }) {
                seriesWorkDao.upsert(
                    SeriesWorkEntity(
                        seriesId = seriesId,
                        workId = workId,
                        position = nextPosition,
                        positionLabel = nextPosition.toInt().toString(),
                        addedAt = now,
                    ),
                )
            }
        }
    }

    override suspend fun removeCatalogueItem(seriesId: String, itemId: String) {
        val now = time.nowEpochMs()
        db.withTransaction {
            val item = catalogueItemDao.getById(itemId)
                ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
            if (item.seriesId != seriesId) throw DomainException(DomainError.GROUP_NOT_FOUND)
            if (item.provider == ExternalProvider.FANTLAB) {
                catalogueItemDao.upsert(
                    item.copy(status = SeriesCatalogueStatus.MISSING, lastUpdatedAt = now),
                )
            } else {
                catalogueItemDao.deleteById(item.id)
            }
            item.workId?.let { workId ->
                val stillRepresented = catalogueItemDao.getForSeries(seriesId).any {
                    it.workId == workId && it.status != SeriesCatalogueStatus.MISSING
                }
                if (!stillRepresented) seriesWorkDao.deleteMember(seriesId, workId)
            }
            catalogueItemDao.getForSeries(seriesId)
                .filter { it.status != SeriesCatalogueStatus.MISSING }
                .sortedBy { it.position ?: Double.MAX_VALUE }
                .forEachIndexed { index, visible ->
                    val position = (index + 1).toDouble()
                    if (visible.position != position) {
                        catalogueItemDao.upsert(
                            visible.copy(position = position, positionLabel = (index + 1).toString()),
                        )
                    }
                }
        }
    }

    override suspend fun reorderCatalogue(seriesId: String, orderedItemIds: List<String>) {
        val now = time.nowEpochMs()
        db.withTransaction {
            val items = catalogueItemDao.getForSeries(seriesId).associateBy { it.id }
            orderedItemIds.forEachIndexed { index, itemId ->
                val item = items[itemId] ?: return@forEachIndexed
                if (item.status == SeriesCatalogueStatus.MISSING) return@forEachIndexed
                val position = (index + 1).toDouble()
                catalogueItemDao.upsert(
                    item.copy(
                        position = position,
                        positionLabel = (index + 1).toString(),
                        lastUpdatedAt = now,
                    ),
                )
            }
        }
    }

    override suspend fun importCatalogueItem(seriesId: String, itemId: String): String {
        val item = catalogueItemDao.getById(itemId) ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
        if (item.seriesId != seriesId) throw DomainException(DomainError.GROUP_NOT_FOUND)
        item.workId?.let { return it }
        val book = CatalogueBook(
            provider = ExternalProvider.FANTLAB,
            externalId = item.externalId,
            title = item.title,
            subtitle = null,
            authors = item.authors.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            description = item.description,
            publishedYear = item.year,
            languageCode = null,
            pageCount = null,
            publisher = null,
            isbn10 = null,
            isbn13 = null,
            coverUrl = item.imageUrl,
            sources = listOf(
                CatalogueSource(
                    provider = ExternalProvider.FANTLAB,
                    externalId = item.externalId,
                    url = "https://fantlab.ru/work${item.externalId.removePrefix("work:")}",
                ),
            ),
            originalTitle = item.originalTitle,
            altTitles = decodeAltTitles(item.altTitles),
        )
        val workId = catalogueRepository.importBook(book)
        val now = time.nowEpochMs()
        db.withTransaction {
            val current = catalogueItemDao.getById(itemId) ?: return@withTransaction
            catalogueItemDao.upsert(current.copy(workId = workId, lastUpdatedAt = now))
            if (seriesWorkDao.getForWork(workId).none { it.seriesId == seriesId }) {
                seriesWorkDao.upsert(
                    SeriesWorkEntity(
                        seriesId = seriesId,
                        workId = workId,
                        position = current.position ?: (seriesWorkDao.maxPosition(seriesId) + 1.0),
                        positionLabel = current.positionLabel,
                        addedAt = now,
                    ),
                )
            }
        }
        return workId
    }
}

