package com.librarium.app.data.repository

import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.Author
import com.librarium.app.domain.model.Cover
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkDetails
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.repository.WorkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkRepositoryImpl @Inject constructor(
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val editionDao: EditionDao,
    private val coverDao: CoverDao,
    private val dataStore: LibraryDataStore,
    private val workPersistence: WorkPersistence,
) : WorkRepository {

    override fun observeLibrary(): Flow<List<WorkSummary>> =
        combine(dataStore.core, dataStore.groupings, dataStore.reading) { core, groupings, reading ->
            SummaryBuilder.buildSummaries(core, groupings, reading)
        }

    override fun observeWorkSummariesByIds(workIds: Flow<List<String>>): Flow<List<WorkSummary>> =
        combine(observeLibrary(), workIds) { library, ids ->
            val order = ids.withIndex().associate { it.value to it.index }
            library.filter { it.work.id in order }.sortedBy { order[it.work.id] }
        }

    override fun observeWorkDetails(workId: String): Flow<WorkDetails?> {
        val base = combine(
            workDao.observeById(workId),
            dataStore.core,
            dataStore.groupings,
            dataStore.reading,
            editionDao.observeForWork(workId),
        ) { work, core, groupings, reading, editions ->
            work ?: return@combine null
            val authors = core.workAuthors
                .filter { it.workId == workId }
                .sortedBy { it.position }
                .mapNotNull { link -> core.authors.firstOrNull { it.id == link.authorId } }
            WorkDetailsBuilder.build(
                work = work,
                authors = authors,
                editions = editions,
                groupings = groupings,
                reading = reading,
                cover = null,
            )
        }
        return combine(base, workDao.observeById(workId), coverDao.observeAll()) { details, work, covers ->
            val cover = work?.coverId?.let { id -> covers.firstOrNull { it.id == id } }
            details?.copy(cover = cover?.toDomain())
        }
    }

    override suspend fun getWork(workId: String): Work? = workDao.getById(workId)?.toDomain()

    override suspend fun getAllWorks(): List<Work> = workDao.getAll().map { it.toDomain() }

    override fun observeAuthors(): Flow<List<Author>> =
        authorDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCover(id: String): Cover? = coverDao.getById(id)?.toDomain()

    override suspend fun saveWork(draft: WorkDraft): String = workPersistence.save(draft)

    override suspend fun deleteWork(workId: String) = workPersistence.delete(workId)
}
