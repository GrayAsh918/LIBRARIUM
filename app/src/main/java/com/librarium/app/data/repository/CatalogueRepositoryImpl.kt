package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.remote.SearchCoordinator
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueEdition
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.ExternalProvider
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
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val time: TimeProvider,
) : CatalogueRepository {

    override fun search(query: String, page: Int): Flow<CatalogueSearchSnapshot> =
        coordinator.search(query, page)

    override suspend fun importBook(book: CatalogueBook): String {
        val existing = findExisting(book)
        if (existing != null) {
            persistEditionsAndReferences(existing, book)
            ensureSeries(existing, book)
            return existing
        }

        val editions = book.allEditions()
        val preferred = editions.firstOrNull()
        val cover = book.coverUrl?.let { url -> downloadCover(url, book) }
        val workId = workRepository.saveWork(
            WorkDraft(
                title = book.title,
                subtitle = book.subtitle,
                authors = book.authors,
                description = book.description,
                publicationYear = book.publishedYear ?: preferred?.year,
                languageCode = book.languageCode ?: preferred?.languageCode,
                workType = book.workType ?: WorkType.OTHER,
                pageCount = book.pageCount ?: preferred?.pageCount,
                coverDraft = cover,
            ),
        )
        persistEditionsAndReferences(workId, book)
        ensureSeries(workId, book)
        return workId
    }

    private suspend fun findExisting(book: CatalogueBook): String? {
        extractIsbns(book).forEach { isbn ->
            editionDao.findByIsbn(isbn)?.let { return it.workId }
        }
        val titles = normalizedTitles(book)
        val author = normalizeForMatch(book.authors.firstOrNull().orEmpty())
        if (titles.isEmpty() || author.isEmpty()) return null
        return workRepository.observeLibrary().first()
            .firstOrNull { summary ->
                normalizeForMatch(summary.work.title) in titles &&
                    normalizeForMatch(summary.authorNames.substringBefore(',')) == author &&
                    (book.publishedYear == null ||
                        summary.work.publicationYear == null ||
                        book.publishedYear == summary.work.publicationYear)
            }
            ?.work
            ?.id
    }

    private fun extractIsbns(book: CatalogueBook): List<String> =
        (listOfNotNull(book.isbn13, book.isbn10) + book.allEditions().flatMap {
            listOfNotNull(it.isbn13, it.isbn10)
        }).map { it.replace("-", "").trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun normalizedTitles(book: CatalogueBook): Set<String> =
        (listOfNotNull(book.title, book.originalTitle) + book.altTitles)
            .map(::normalizeForMatch)
            .filter { it.isNotEmpty() }
            .toSet()

    private suspend fun persistEditionsAndReferences(workId: String, book: CatalogueBook) {
        val now = time.nowEpochMs()
        db.withTransaction {
            book.allEditions().forEach { edition ->
                val isbn = edition.isbn13 ?: edition.isbn10
                val byIsbn = isbn?.let { editionDao.findByIsbn(it) }
                val byReference = edition.externalId?.let {
                    externalReferenceDao.find(ExternalProvider.FANTLAB, it)
                }
                val editionId = when {
                    byIsbn != null && byIsbn.workId == workId -> byIsbn.id
                    byReference?.editionId != null && byReference.workId == workId -> byReference.editionId
                    byIsbn != null -> null
                    else -> createEdition(workId, edition, now)
                }
                if (editionId == null) return@forEach
                edition.externalId?.let { externalId ->
                    val previous = externalReferenceDao.find(ExternalProvider.FANTLAB, externalId)
                    externalReferenceDao.upsert(
                        ExternalReferenceEntity(
                            provider = ExternalProvider.FANTLAB,
                            externalId = externalId,
                            id = previous?.id ?: UUID.randomUUID().toString(),
                            workId = workId,
                            editionId = editionId,
                            externalUrl = edition.sourceUrl ?: previous?.externalUrl,
                            lastFetchedAt = now,
                        ),
                    )
                }
            }

            book.allSources().forEach { source ->
                val previous = externalReferenceDao.find(source.provider, source.externalId)
                externalReferenceDao.upsert(
                    ExternalReferenceEntity(
                        provider = source.provider,
                        externalId = source.externalId,
                        id = previous?.id ?: UUID.randomUUID().toString(),
                        workId = workId,
                        editionId = previous?.editionId,
                        externalUrl = source.url ?: previous?.externalUrl,
                        lastFetchedAt = now,
                    ),
                )
            }
        }
    }

    private suspend fun createEdition(workId: String, source: CatalogueEdition, now: Long): String {
        val id = UUID.randomUUID().toString()
        editionDao.upsert(
            EditionEntity(
                id = id,
                workId = workId,
                title = source.title,
                publisher = source.publisher,
                publicationYear = source.year,
                isbn10 = source.isbn10,
                isbn13 = source.isbn13,
                languageCode = source.languageCode,
                pageCount = source.pageCount,
                formatHint = null,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    private suspend fun ensureSeries(workId: String, book: CatalogueBook) {
        val title = book.seriesTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val now = time.nowEpochMs()
        db.withTransaction {
            val existingSeries = seriesDao.getAll().firstOrNull {
                normalizeForMatch(it.name) == normalizeForMatch(title)
            }
            val seriesId = existingSeries?.id ?: UUID.randomUUID().toString()
            if (existingSeries == null) {
                seriesDao.upsert(
                    SeriesEntity(
                        id = seriesId,
                        name = title,
                        description = null,
                        coverId = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            val alreadyLinked = seriesWorkDao.getForWork(workId).any { it.seriesId == seriesId }
            if (!alreadyLinked) {
                val position = book.seriesPosition?.toDouble()
                    ?: (seriesWorkDao.maxPosition(seriesId) + 1.0)
                seriesWorkDao.upsert(
                    SeriesWorkEntity(
                        seriesId = seriesId,
                        workId = workId,
                        position = position,
                        positionLabel = null,
                        addedAt = now,
                    ),
                )
            }
            book.seriesExternalId?.let { externalId ->
                val previous = externalReferenceDao.find(ExternalProvider.FANTLAB, externalId)
                externalReferenceDao.upsert(
                    ExternalReferenceEntity(
                        provider = ExternalProvider.FANTLAB,
                        externalId = externalId,
                        id = previous?.id ?: UUID.randomUUID().toString(),
                        workId = workId,
                        editionId = null,
                        externalUrl = previous?.externalUrl,
                        lastFetchedAt = now,
                    ),
                )
            }
        }
    }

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
