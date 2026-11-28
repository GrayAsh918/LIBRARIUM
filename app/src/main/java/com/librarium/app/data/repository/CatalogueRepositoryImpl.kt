package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.remote.SearchCoordinator
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.CatalogueRepository
import com.librarium.app.domain.repository.WorkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogueRepositoryImpl @Inject constructor(
    private val coordinator: SearchCoordinator,
    private val workRepository: WorkRepository,
    private val coverStorage: CoverStorage,
    private val client: OkHttpClient,
    private val db: LibrariumDatabase,
    private val editionDao: EditionDao,
    private val externalReferenceDao: ExternalReferenceDao,
    private val time: TimeProvider,
) : CatalogueRepository {

    override fun search(query: String, page: Int): Flow<CatalogueSearchSnapshot> =
        coordinator.search(query, page)

    override suspend fun importBook(book: CatalogueBook): String {
        val existingIsbn = book.isbn13 ?: book.isbn10
        if (!existingIsbn.isNullOrBlank()) {
            val edition = editionDao.findByIsbn(existingIsbn)
            if (edition != null) {
                persistReferences(edition.workId, edition.id, book)
                return edition.workId
            }
        }
        val existingByTitle = findExistingByTitle(book)
        if (existingByTitle != null) {
            persistReferences(existingByTitle, null, book)
            return existingByTitle
        }

        val cover = book.coverUrl?.let { url -> downloadCover(url, book) }
        val workId = workRepository.saveWork(
            WorkDraft(
                title = book.title,
                subtitle = book.subtitle,
                authors = book.authors,
                description = book.description,
                publicationYear = book.publishedYear,
                languageCode = book.languageCode,
                workType = WorkType.OTHER,
                pageCount = book.pageCount,
                coverDraft = cover,
            ),
        )

        val now = time.nowEpochMs()
        val editionId = if (hasEditionData(book)) UUID.randomUUID().toString() else null
        db.withTransaction {
            if (editionId != null) {
                editionDao.upsert(
                    EditionEntity(
                        id = editionId,
                        workId = workId,
                        title = book.title,
                        publisher = book.publisher,
                        publicationYear = book.publishedYear,
                        isbn10 = book.isbn10,
                        isbn13 = book.isbn13,
                        languageCode = book.languageCode,
                        pageCount = book.pageCount,
                        formatHint = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            book.allSources().forEach { source ->
                val previous = externalReferenceDao.find(source.provider, source.externalId)
                externalReferenceDao.upsert(
                    ExternalReferenceEntity(
                        provider = source.provider,
                        externalId = source.externalId,
                        id = previous?.id ?: UUID.randomUUID().toString(),
                        workId = workId,
                        editionId = editionId ?: previous?.editionId,
                        externalUrl = source.url ?: previous?.externalUrl,
                        lastFetchedAt = now,
                    ),
                )
            }
        }
        return workId
    }

    private suspend fun findExistingByTitle(book: CatalogueBook): String? {
        val title = normalizeForMatch(book.title)
        val author = normalizeForMatch(book.authors.firstOrNull().orEmpty())
        if (title.isEmpty() || author.isEmpty()) return null
        return workRepository.observeLibrary().first()
            .firstOrNull { summary ->
                normalizeForMatch(summary.work.title) == title &&
                    normalizeForMatch(summary.authorNames.substringBefore(',')) == author &&
                    (book.publishedYear == null ||
                        summary.work.publicationYear == null ||
                        summary.work.publicationYear == book.publishedYear)
            }
            ?.work
            ?.id
    }

    private suspend fun persistReferences(workId: String, editionId: String?, book: CatalogueBook) {
        val now = time.nowEpochMs()
        db.withTransaction {
            book.allSources().forEach { source ->
                val previous = externalReferenceDao.find(source.provider, source.externalId)
                externalReferenceDao.upsert(
                    ExternalReferenceEntity(
                        provider = source.provider,
                        externalId = source.externalId,
                        id = previous?.id ?: UUID.randomUUID().toString(),
                        workId = workId,
                        editionId = editionId ?: previous?.editionId,
                        externalUrl = source.url ?: previous?.externalUrl,
                        lastFetchedAt = now,
                    ),
                )
            }
        }
    }

    private fun hasEditionData(book: CatalogueBook): Boolean =
        !book.isbn10.isNullOrBlank() ||
            !book.isbn13.isNullOrBlank() ||
            !book.publisher.isNullOrBlank() ||
            book.pageCount != null ||
            !book.languageCode.isNullOrBlank()

    private suspend fun downloadCover(url: String, book: CatalogueBook): CoverDraft? =
        withContext(Dispatchers.IO) {
            runCatching {
                val httpsUrl = url.replace("http://", "https://")
                val request = Request.Builder().url(httpsUrl).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    val output = ByteArrayOutputStream()
                    body.byteStream().use { stream ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_COVER_BYTES) return@withContext null
                            output.write(buffer, 0, read)
                        }
                    }
                    coverStorage.importFromBytes(
                        bytes = output.toByteArray(),
                        sourceProvider = book.provider.name,
                        sourceUrl = httpsUrl,
                    )
                }
            }.getOrNull()
        }

    private companion object {
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
    }
}
