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

interface OpenLibraryApi {
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int,
        @Query("limit") limit: Int = PAGE_SIZE,
        @Query("fields") fields: String = FIELDS,
    ): Response<OpenLibraryResponse>

    companion object {
        const val PAGE_SIZE = 20
        const val FIELDS =
            "key,title,subtitle,author_name,first_publish_year,isbn,cover_i,language,number_of_pages_median,publisher"
    }
}

/** Open Library Search + Covers adapters. No key or registration is required. */
class OpenLibraryProvider(
    client: OkHttpClient,
    json: Json,
    baseUrl: String = DEFAULT_BASE_URL,
) : BookSearchProvider {

    override val provider: ExternalProvider = ExternalProvider.OPEN_LIBRARY
    override val timeoutMillis: Long = 12_000

    private val api: OpenLibraryApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(OpenLibraryApi::class.java)

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome {
        if (query.isBlank()) {
            return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = api.search(
                    query = query,
                    page = page + 1,
                    limit = OpenLibraryApi.PAGE_SIZE,
                )
                if (!response.isSuccessful) {
                    return@withContext httpFailure(provider, response.code(), response.message())
                }
                val body = response.body()
                    ?: return@withContext httpFailure(provider, response.code(), "empty body")
                val books = body.docs.mapNotNull { it.toCatalogueBook() }
                ProviderSearchOutcome(
                    provider = provider,
                    status = if (books.isEmpty()) SearchProviderStatus.EMPTY else SearchProviderStatus.SUCCESS,
                    books = books,
                    hasMore = body.start + body.docs.size < body.numFound,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                unexpectedFailure(provider, throwable)
            }
        }
    }

    private fun OpenLibraryDoc.toCatalogueBook(): CatalogueBook? {
        val title = title.trim()
        if (title.isEmpty()) return null
        val normalizedIsbns = isbn.map { it.replace("-", "").trim() }.filter { it.isNotEmpty() }
        val isbn13 = normalizedIsbns.firstOrNull { it.length == 13 }
        val isbn10 = normalizedIsbns.firstOrNull { it.length == 10 }
        val id = key.ifEmpty { "title:$title|$firstPublishYear" }
        val url = key.takeIf { it.isNotBlank() }?.let { "https://openlibrary.org$it" }
        return CatalogueBook(
            provider = provider,
            externalId = id,
            title = title,
            subtitle = subtitle?.trim()?.takeIf { it.isNotEmpty() },
            authors = authorName.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            description = null,
            publishedYear = firstPublishYear?.takeIf { it > 0 },
            languageCode = language.firstOrNull()?.let { iso1(it) },
            pageCount = numberOfPagesMedian?.takeIf { it > 0 },
            publisher = publisher.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" },
            sources = listOf(CatalogueSource(provider, id, url)),
        )
    }

    private fun iso1(code: String): String? = when (code.lowercase()) {
        "rus" -> "ru"
        "eng" -> "en"
        "fre", "fra" -> "fr"
        "ger", "deu" -> "de"
        "spa" -> "es"
        "ita" -> "it"
        "pol" -> "pl"
        "ukr" -> "uk"
        else -> code.takeIf { it.length == 2 }
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://openlibrary.org/"
    }
}
