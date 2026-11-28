package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.data.mapper.toEntity
import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.CollectionDetails
import com.librarium.app.domain.model.CollectionDraft
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.repository.CollectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollectionRepositoryImpl @Inject constructor(
    private val db: LibrariumDatabase,
    private val collectionDao: CollectionDao,
    private val collectionItemDao: CollectionItemDao,
    private val coverDao: CoverDao,
    private val coverStorage: CoverStorage,
    private val dataStore: LibraryDataStore,
    private val time: TimeProvider,
) : CollectionRepository {

    override fun observeAll(): Flow<List<Collection>> =
        dataStore.groupings.map { data -> data.collections.map { it.toDomain() } }

    override fun observeDetails(collectionId: String): Flow<CollectionDetails?> = combine(
        dataStore.groupings,
        dataStore.core,
        dataStore.reading,
        coverDao.observeAll(),
    ) { groupings, core, reading, covers ->
        val collection = groupings.collections.firstOrNull { it.id == collectionId } ?: return@combine null
        val worksById = core.works.associateBy { it.id }
        val memberLinks = groupings.collectionItems
            .filter { it.collectionId == collectionId }
            .sortedBy { it.position }
        val seen = mutableSetOf<String>()
        val members = memberLinks
            .filter { seen.add(it.workId) }
            .mapNotNull { item ->
                val work = worksById[item.workId] ?: return@mapNotNull null
                GroupMemberBuilder.build(work, core, reading, null)
            }
        CollectionDetails(
            collection = collection.toDomain(),
            cover = covers.firstOrNull { it.id == collection.coverId }?.toDomain(),
            members = members,
        )
    }


    override suspend fun save(draft: CollectionDraft): String {
        val title = draft.title.trim()
        if (title.isEmpty()) throw DomainException(DomainError.EMPTY_TITLE)
        val now = time.nowEpochMs()
        val id = draft.id ?: UUID.randomUUID().toString()
        var removedCover: CoverEntity? = null

        db.withTransaction {
            val existing = draft.id?.let { collectionDao.getById(it) }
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
            collectionDao.upsert(
                CollectionEntity(
                    id = id,
                    title = title,
                    description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
                    editorOrAuthor = draft.editorOrAuthor?.trim()?.takeIf { it.isNotEmpty() },
                    publisher = draft.publisher?.trim()?.takeIf { it.isNotEmpty() },
                    publicationYear = draft.publicationYear,
                    isbn = draft.isbn?.trim()?.takeIf { it.isNotEmpty() },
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

    override suspend fun delete(collectionId: String) {
        var removedCover: CoverEntity? = null
        db.withTransaction {
            val collection = collectionDao.getById(collectionId) ?: return@withTransaction
            removedCover = collection.coverId?.let { coverDao.getById(it) }
            collectionDao.deleteById(collectionId)
            coverDao.deleteUnreferenced()
        }
        removedCover?.let { coverStorage.deleteFiles(it.relativePath, it.thumbnailRelativePath) }
    }

    override suspend fun addWork(collectionId: String, workId: String, position: Int?) {
        db.withTransaction {
            collectionDao.getById(collectionId) ?: throw DomainException(DomainError.GROUP_NOT_FOUND)
            val existing = collectionItemDao.getForWork(workId).any { it.collectionId == collectionId }
            if (existing) throw DomainException(DomainError.DUPLICATE_MEMBERSHIP)

            val current = collectionItemDao.getForCollection(collectionId)
            val insertPosition = position?.coerceIn(0, current.size) ?: current.size
            if (insertPosition < current.size) {
                current.filter { it.position >= insertPosition }.forEach { item ->
                    collectionItemDao.update(item.copy(position = item.position + 1))
                }
            }
            collectionItemDao.insert(
                CollectionItemEntity(
                    collectionId = collectionId,
                    workId = workId,
                    position = insertPosition,
                    addedAt = time.nowEpochMs(),
                ),
            )
        }
    }

    override suspend fun removeWork(collectionId: String, workId: String) {
        db.withTransaction {
            collectionItemDao.deleteMember(collectionId, workId)
            collectionItemDao.getForCollection(collectionId)
                .sortedBy { it.position }
                .forEachIndexed { index, item ->
                    if (item.position != index) {
                        collectionItemDao.update(item.copy(position = index))
                    }
                }
        }
    }

    override suspend fun reorder(collectionId: String, orderedWorkIds: List<String>) {
        db.withTransaction {
            val current = collectionItemDao.getForCollection(collectionId).associateBy { it.workId }
            orderedWorkIds.forEachIndexed { index, workId ->
                val item = current[workId] ?: return@forEachIndexed
                collectionItemDao.update(item.copy(position = index))
            }
        }
    }
}
