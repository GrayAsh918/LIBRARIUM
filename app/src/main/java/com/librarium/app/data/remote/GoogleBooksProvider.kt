package com.librarium.app.data.remote

import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleBooksApi {
    @GET("books/v1/volumes")
    suspend fun search(
        @Query("q") query: String,
        @Query("startIndex") startIndex: Int,
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
        @Query("printType") printType: String = "books",
    ): Response<GoogleBooksResponse>

    companion object {
        const val PAGE_SIZE = 20
    }
}

/**
 * Google Books adapter. The public endpoint may be rate limited without an API key; that is a
 * normal provider state (RATE_LIMITED), never a reason to fail the whole search.
 */
class GoogleBooksProvider(
    client: OkHttpClient,
    json: Json,
    baseUrl: String = DEFAULT_BASE_URL,
) : BookSearchProvider {

    override val provider: ExternalProvider = ExternalProvider.GOOGLE_BOOKS
    override val timeoutMillis: Long = 8_000

    private val api: GoogleBooksApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GoogleBooksApi::class.java)

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome {
        if (query.isBlank()) {
            return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
        }
        return withContext(Dispatchers.IO) {
            try {
                val startIndex = page * GoogleBooksApi.PAGE_SIZE
                val response = api.search(
                    query = query,
                    startIndex = startIndex,
                    maxResults = GoogleBooksApi.PAGE_SIZE,
                )
                if (!response.isSuccessful) {
                    return@withContext httpFailure(provider, response.code(), response.message())
                }
                val body = response.body()
                    ?: return@withContext httpFailure(provider, response.code(), "empty body")
                val books = body.items.mapNotNull { it.toCatalogueBook() }
                ProviderSearchOutcome(
                    provider = provider,
                    status = if (books.isEmpty()) SearchProviderStatus.EMPTY else SearchProviderStatus.SUCCESS,
                    books = books,
                    hasMore = body.totalItems > startIndex + body.items.size,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                unexpectedFailure(provider, throwable)
            }
        }
    }

    private fun GoogleVolume.toCatalogueBook(): CatalogueBook? {
        val title = volumeInfo.title.trim()
        if (title.isEmpty()) return null
        val isbn13 = volumeInfo.industryIdentifiers.firstOrNull { it.type == "ISBN_13" }?.identifier
            ?.replace("-", "")?.trim()?.takeIf { it.isNotEmpty() }
        val isbn10 = volumeInfo.industryIdentifiers.firstOrNull { it.type == "ISBN_10" }?.identifier
            ?.replace("-", "")?.trim()?.takeIf { it.isNotEmpty() }
        val cover = volumeInfo.imageLinks?.thumbnail ?: volumeInfo.imageLinks?.smallThumbnail
        val year = volumeInfo.publishedDate
            ?.let { Regex("""(\d{4})""").find(it)?.value?.toIntOrNull() }
        val url = "https://books.google.com/books?id=$id"
        return CatalogueBook(
            provider = provider,
            externalId = id,
            title = title,
            subtitle = volumeInfo.subtitle?.trim()?.takeIf { it.isNotEmpty() },
            authors = volumeInfo.authors.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            description = volumeInfo.description?.trim()?.takeIf { it.isNotEmpty() },
            publishedYear = year,
            languageCode = volumeInfo.language,
            pageCount = volumeInfo.pageCount?.takeIf { it > 0 },
            publisher = volumeInfo.publisher?.trim()?.takeIf { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            coverUrl = cover?.replace("http://", "https://")?.replace("&edge=curl", ""),
            sources = listOf(CatalogueSource(provider, id, url)),
        )
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://www.googleapis.com/"
    }
}
