package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.common.sortKeyFor
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.mapper.toEntity
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.WorkDraft
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Transactional writes for works, their authors and their cover files. */
@Singleton
class WorkPersistence @Inject constructor(
    private val db: LibrariumDatabase,
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val workAuthorDao: WorkAuthorDao,
    private val coverDao: CoverDao,
    private val coverStorage: CoverStorage,
    private val time: TimeProvider,
) {

    suspend fun save(draft: WorkDraft): String {
        val title = draft.title.trim()
        if (title.isEmpty()) throw DomainException(DomainError.EMPTY_TITLE)
        draft.publicationYear?.let {
            if (it !in 0..2999) throw DomainException(DomainError.INVALID_YEAR)
        }
        draft.pageCount?.let {
            if (it <= 0) throw DomainException(DomainError.INVALID_PAGE_COUNT)
        }

        val now = time.nowEpochMs()
        val id = draft.id ?: UUID.randomUUID().toString()
        var removedCover: CoverEntity? = null

        db.withTransaction {
            val existing = draft.id?.let { workDao.getById(it) }
            if (draft.id != null && existing == null) throw DomainException(DomainError.WORK_NOT_FOUND)

            var coverId = existing?.coverId
            if (draft.coverDraft != null) {
                val newCoverId = UUID.randomUUID().toString()
                coverDao.upsert(draft.coverDraft.toEntity(newCoverId, now))
                if (existing?.coverId != null) {
                    removedCover = coverDao.getById(existing.coverId)
                }
                coverId = newCoverId
            } else if (draft.coverId != null) {
                coverId = draft.coverId
            }

            workDao.upsert(
                WorkEntity(
                    id = id,
                    title = title,
                    subtitle = draft.subtitle?.trim()?.takeIf { it.isNotEmpty() },
                    description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
                    publicationYear = draft.publicationYear,
                    languageCode = draft.languageCode?.trim()?.takeIf { it.isNotEmpty() },
                    workType = draft.workType,
                    pageCount = draft.pageCount,
                    sortTitle = sortKeyFor(title),
                    coverId = coverId,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )

            workAuthorDao.deleteForWork(id)
            val authorNames = draft.authors
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { normalizeForMatch(it) }
            authorNames.forEachIndexed { index, name ->
                val normalized = normalizeForMatch(name)
                val existingAuthor = authorDao.getByNormalizedName(normalized)
                val authorId = existingAuthor?.id ?: UUID.randomUUID().toString().also { newId ->
                    authorDao.upsert(AuthorEntity(id = newId, displayName = name, normalizedName = normalized))
                }
                workAuthorDao.upsert(WorkAuthorEntity(workId = id, authorId = authorId, position = index))
            }

            removedCover?.let { coverDao.deleteById(it.id) }
            authorDao.deleteOrphans()
            coverDao.deleteUnreferenced()
        }

        removedCover?.let { cover ->
            coverStorage.deleteFiles(cover.relativePath, cover.thumbnailRelativePath)
        }
        return id
    }

    suspend fun delete(workId: String) {
        var removedCover: CoverEntity? = null
        db.withTransaction {
            val work = workDao.getById(workId) ?: return@withTransaction
            removedCover = work.coverId?.let { coverDao.getById(it) }
            workDao.deleteById(workId)
            authorDao.deleteOrphans()
            coverDao.deleteUnreferenced()
        }
        removedCover?.let { cover ->
            if (coverDao.getById(cover.id) == null) {
                coverStorage.deleteFiles(cover.relativePath, cover.thumbnailRelativePath)
            }
        }
    }
}
