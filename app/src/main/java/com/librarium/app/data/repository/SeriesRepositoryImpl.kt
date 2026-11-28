package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.data.mapper.toEntity
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.SeriesDetails
import com.librarium.app.domain.model.SeriesDraft
import com.librarium.app.domain.repository.SeriesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeriesRepositoryImpl @Inject constructor(
    private val db: LibrariumDatabase,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val coverDao: CoverDao,
    private val coverStorage: CoverStorage,
    private val dataStore: LibraryDataStore,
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
        val members = groupings.seriesWorks
            .filter { it.seriesId == seriesId }
            .sortedWith(
                compareBy(
                    { it.position ?: Double.MAX_VALUE },
                    { it.positionLabel.orEmpty() },
                    { it.addedAt },
                ),
            )
            .mapNotNull { link ->
                val work = worksById[link.workId] ?: return@mapNotNull null
                GroupMemberBuilder.build(work, core, reading, link.positionLabel)
            }
        SeriesDetails(
            series = series.toDomain(),
            cover = covers.firstOrNull { it.id == series.coverId }?.toDomain(),
            members = members,
        )
    }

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
                ),
            )
            removedCover?.let { coverDao.deleteById(it.id) }
            coverDao.deleteUnreferenced()
        }
        removedCover?.let { coverStorage.deleteFiles(it.relativePath, it.thumbnailRelativePath) }
        return id
    }

    override suspend fun delete(seriesId: String) {
        var removedCover: CoverEntity? = null
        db.withTransaction {
            val series = seriesDao.getById(seriesId) ?: return@withTransaction
            removedCover = series.coverId?.let { coverDao.getById(it) }
            seriesDao.deleteById(seriesId)
            coverDao.deleteUnreferenced()
        }
        removedCover?.let { coverStorage.deleteFiles(it.relativePath, it.thumbnailRelativePath) }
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
}

