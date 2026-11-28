package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.diagnostics.CatalogueDiagnostics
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
import com.librarium.app.domain.model.CatalogueSeriesLink
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesSyncStatus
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
    private val scheduler: SeriesSyncScheduler,
    private val diagnostics: CatalogueDiagnostics,
    private val time: TimeProvider,
) : CatalogueRepository {

    override fun search(query: String, page: Int): Flow<CatalogueSearchSnapshot> =
        coordinator.search(query, page)

    override suspend fun importBook(book: CatalogueBook): String {
        val existing = findExisting(book)
        if (existing != null) {
            persistEditionsAndReferences(existing, book)
            scheduleSeries(existing, book)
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
        scheduleSeries(workId, book)
        return workId
    }

    private suspend fun findExisting(book: CatalogueBook): String? {
        // A provider work ID is the strongest identity signal.
        externalReferenceDao.find(book.provider, book.externalId)?.let { reference ->
            return reference.workId
        }

        val titles = normalizedTitles(book)
        val author = normalizeForMatch(book.authors.firstOrNull().orEmpty())
        val library = workRepository.observeLibrary().first()
        val referencesByWork = externalReferenceDao.getAll().groupBy { it.workId }
        fun hasProviderIdentityConflict(workId: String): Boolean {
            val sameProvider = referencesByWork[workId].orEmpty()
                .filter { it.provider == book.provider && it.editionId == null }
            return sameProvider.isNotEmpty() &&
                sameProvider.none { it.externalId == book.externalId }
        }

        if (titles.isNotEmpty() && author.isNotEmpty()) {
            library.firstOrNull { summary ->
                !hasProviderIdentityConflict(summary.work.id) &&
                    normalizeForMatch(summary.work.title) in titles &&
                    normalizeForMatch(summary.authorNames.substringBefore(',')) == author &&
                    (book.publishedYear == null ||
                        summary.work.publicationYear == null ||
                        book.publishedYear == summary.work.publicationYear)
            }?.let { return it.work.id }
        }

        // ISBN is only a hint. It must not merge different works or authors.
        extractIsbns(book).forEach { isbn ->
            val edition = editionDao.findByIsbn(isbn) ?: return@forEach
            if (hasProviderIdentityConflict(edition.workId)) {
                diagnostics.importConflict(
                    "ISBN $isbn belongs to work ${edition.workId} with a different " +
                        "${book.provider.name} work ID; incoming ${book.externalId} kept separate",
                )
                return@forEach
            }
            val summary = library.firstOrNull { it.work.id == edition.workId }
            val sameTitle = summary != null && normalizeForMatch(summary.work.title) in titles
            val sameAuthor = summary != null &&
                normalizeForMatch(summary.authorNames.substringBefore(',')) == author
            if (sameTitle && sameAuthor) return edition.workId
            diagnostics.importConflict(
                "ISBN $isbn already belongs to work ${edition.workId}; " +
                    "incoming provider ${book.provider.name} ${book.externalId} kept separate",
            )
        }
        return null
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
                if (byReference != null && byReference.workId != workId) {
                    diagnostics.importConflict(
                        "edition ${edition.externalId} belongs to work ${byReference.workId}; skipped",
                    )
                    return@forEach
                }
                val editionId = when {
                    byIsbn != null && byIsbn.workId == workId -> byIsbn.id
                    byReference?.editionId != null -> byReference.editionId
                    byIsbn != null -> {
                        diagnostics.importConflict(
                            "ISBN $isbn belongs to work ${byIsbn.workId}; edition ${edition.externalId} skipped",
                        )
                        null
                    }
                    else -> createEdition(workId, edition, now)
                }
                if (editionId == null) return@forEach
                edition.externalId?.let { externalId ->
                    val previous = externalReferenceDao.find(ExternalProvider.FANTLAB, externalId)
                    if (previous != null && previous.workId != workId) return@let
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
                if (previous != null && previous.workId != workId) {
                    diagnostics.importConflict(
                        "reference ${source.provider.name}:${source.externalId} belongs to another work; skipped",
                    )
                    return@forEach
                }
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

    private suspend fun scheduleSeries(workId: String, book: CatalogueBook) {
        ensureSeries(workId, book).forEach { (seriesId, cycleId) ->
            scheduler.schedule(seriesId, cycleId)
        }
    }

    private suspend fun ensureSeries(workId: String, book: CatalogueBook): List<Pair<String, Int>> {
        val links = book.seriesLinks.ifEmpty {
            listOfNotNull(
                book.seriesExternalId?.let { externalId ->
                    CatalogueSeriesLink(
                        provider = ExternalProvider.FANTLAB,
                        externalId = externalId,
                        title = book.seriesTitle,
                        position = book.seriesPosition,
                    )
                },
            )
        }
        if (links.isEmpty()) return emptyList()
        val now = time.nowEpochMs()
        val result = mutableListOf<Pair<String, Int>>()
        db.withTransaction {
            links.distinctBy { it.provider to it.externalId }.forEach { link ->
                val title = link.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Серия"
                val existing = seriesDao.findByExternal(link.provider, link.externalId)
                val legacy = if (existing == null) {
                    seriesDao.getAll().firstOrNull { candidate ->
                        candidate.provider == null && candidate.externalId == null &&
                            normalizeForMatch(candidate.name) == normalizeForMatch(title) &&
                            seriesWorkDao.getForWork(workId).any { it.seriesId == candidate.id }
                    }
                } else {
                    null
                }
                val seriesId = existing?.id ?: legacy?.id ?: UUID.randomUUID().toString()
                val series = existing ?: legacy?.copy(
                    provider = link.provider,
                    externalId = link.externalId,
                    syncStatus = SeriesSyncStatus.NOT_LOADED,
                    updatedAt = now,
                ) ?: SeriesEntity(
                    id = seriesId,
                    name = title,
                    description = null,
                    coverId = null,
                    createdAt = now,
                    updatedAt = now,
                    provider = link.provider,
                    externalId = link.externalId,
                    syncStatus = SeriesSyncStatus.NOT_LOADED,
                )
                if (existing == null) {
                    seriesDao.upsert(series)
                }
                val alreadyLinked = seriesWorkDao.getForWork(workId).any { it.seriesId == seriesId }
                if (!alreadyLinked) {
                    val position = book.seriesPosition?.toDouble()
                        ?: link.position?.toDouble()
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
                link.externalId.removePrefix("series:").toIntOrNull()?.let { cycleId ->
                    result += seriesId to cycleId
                }
            }
        }
        return result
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
