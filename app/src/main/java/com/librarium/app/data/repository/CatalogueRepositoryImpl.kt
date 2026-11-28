package com.librarium.app.data.repository

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.remote.BookCatalogueProvider
import com.librarium.app.data.remote.GoogleBooksProvider
import com.librarium.app.data.remote.OpenLibraryProvider
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSearchResult
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.CatalogueRepository
import com.librarium.app.domain.repository.WorkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogueRepositoryImpl @Inject constructor(
    googleBooksProvider: GoogleBooksProvider,
    openLibraryProvider: OpenLibraryProvider,
    private val client: OkHttpClient,
    private val coverStorage: CoverStorage,
    private val workRepository: WorkRepository,
) : CatalogueRepository {

    private val providers: List<BookCatalogueProvider> = listOf(googleBooksProvider, openLibraryProvider)

    override suspend fun search(query: String): CatalogueSearchResult = coroutineScope {
        val normalized = query.trim()
        if (normalized.isEmpty()) return@coroutineScope CatalogueSearchResult()

        val calls = providers.map { provider -> provider to async { provider.search(normalized) } }
        val books = mutableListOf<CatalogueBook>()
        val failed = mutableListOf<com.librarium.app.domain.model.ExternalProvider>()

        calls.forEach { (provider, deferred) ->
            val result = deferred.await()
            result.onSuccess { items -> books.addAll(items) }
            result.onFailure { failed.add(provider.provider) }
        }

        CatalogueSearchResult(books = deduplicate(books), failedProviders = failed)
    }

    override suspend fun importBook(book: CatalogueBook): String {
        val cover = book.coverUrl?.let { url -> downloadCover(url, book) }
        return workRepository.saveWork(
            WorkDraft(
                title = book.title,
                subtitle = book.subtitle,
                authors = book.authors,
                description = book.description,
                publicationYear = book.publishedYear,
                languageCode = book.languageCode,
                workType = WorkType.NOVEL,
                pageCount = book.pageCount,
                coverDraft = cover,
            ),
        )
    }

    private suspend fun downloadCover(url: String, book: CatalogueBook): CoverDraft? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).get().build()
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
                        sourceUrl = url,
                    )
                }
            }.getOrNull()
        }

    private fun deduplicate(books: List<CatalogueBook>): List<CatalogueBook> {
        val result = mutableListOf<CatalogueBook>()
        val isbnKeys = mutableSetOf<String>()
        val titleAuthorKeys = mutableSetOf<String>()

        books.forEach { book ->
            val isbn = book.isbn13?.replace("-", "")?.takeIf { it.isNotBlank() }
                ?: book.isbn10?.replace("-", "")?.takeIf { it.isNotBlank() }
            if (isbn != null && !isbnKeys.add(isbn)) return@forEach

            val titleAuthor = normalizeForMatch(book.title) + "|" +
                normalizeForMatch(book.authors.firstOrNull().orEmpty()) + "|" +
                (book.publishedYear?.toString().orEmpty())
            if (isbn == null && !titleAuthorKeys.add(titleAuthor)) return@forEach

            result.add(book)
        }
        return result
    }

    private companion object {
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
    }
}
