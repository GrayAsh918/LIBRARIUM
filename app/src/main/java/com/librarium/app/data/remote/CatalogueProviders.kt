package com.librarium.app.data.remote

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

interface GoogleBooksApi {
    @GET("books/v1/volumes")
    suspend fun search(
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 20,
        @Query("printType") printType: String = "books",
    ): GoogleBooksResponse
}

interface OpenLibraryApi {
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 20,
        @Query("fields") fields: String = FIELDS,
    ): OpenLibraryResponse

    companion object {
        const val FIELDS =
            "key,title,subtitle,author_name,first_publish_year,isbn,cover_i,language,number_of_pages_median,publisher"
    }
}

/** Google Books adapter. Uses the documented public endpoint without an API key. */
@Singleton
class GoogleBooksProvider @Inject constructor(
    client: OkHttpClient,
    json: Json,
) : BookCatalogueProvider {

    override val provider: ExternalProvider = ExternalProvider.GOOGLE_BOOKS

    private val api: GoogleBooksApi = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GoogleBooksApi::class.java)

    override suspend fun search(query: String): Result<List<CatalogueBook>> = runCatching {
        withContext(Dispatchers.IO) {
            val response = api.search(query)
            response.items.mapNotNull { volume -> volume.toCatalogueBook() }
        }
    }

    private fun GoogleVolume.toCatalogueBook(): CatalogueBook? {
        val title = volumeInfo.title.trim()
        if (title.isEmpty()) return null
        val isbn13 = volumeInfo.industryIdentifiers.firstOrNull { it.type == "ISBN_13" }?.identifier
        val isbn10 = volumeInfo.industryIdentifiers.firstOrNull { it.type == "ISBN_10" }?.identifier
        val cover = volumeInfo.imageLinks?.thumbnail ?: volumeInfo.imageLinks?.smallThumbnail
        val year = volumeInfo.publishedDate
            ?.let { Regex("""(\d{4})""").find(it)?.value?.toIntOrNull() }
        return CatalogueBook(
            provider = ExternalProvider.GOOGLE_BOOKS,
            externalId = id,
            title = title,
            subtitle = volumeInfo.subtitle?.trim()?.takeIf { it.isNotEmpty() },
            authors = volumeInfo.authors.map { it.trim() }.filter { it.isNotEmpty() },
            description = volumeInfo.description?.trim()?.takeIf { it.isNotEmpty() },
            publishedYear = year,
            languageCode = volumeInfo.language,
            pageCount = volumeInfo.pageCount,
            publisher = volumeInfo.publisher?.trim()?.takeIf { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            coverUrl = cover?.replace("http://", "https://")?.replace("&edge=curl", ""),
        )
    }
}

/** Open Library adapter (Search + Covers APIs, no key required). */
@Singleton
class OpenLibraryProvider @Inject constructor(
    client: OkHttpClient,
    json: Json,
) : BookCatalogueProvider {

    override val provider: ExternalProvider = ExternalProvider.OPEN_LIBRARY

    private val api: OpenLibraryApi = Retrofit.Builder()
        .baseUrl("https://openlibrary.org/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(OpenLibraryApi::class.java)

    override suspend fun search(query: String): Result<List<CatalogueBook>> = runCatching {
        withContext(Dispatchers.IO) {
            api.search(query).docs.mapNotNull { doc -> doc.toCatalogueBook() }
        }
    }

    private fun OpenLibraryDoc.toCatalogueBook(): CatalogueBook? {
        val title = title.trim()
        if (title.isEmpty()) return null
        val isbn13 = isbn.firstOrNull { it.replace("-", "").length == 13 }
        val isbn10 = isbn.firstOrNull { it.replace("-", "").length == 10 }
        return CatalogueBook(
            provider = ExternalProvider.OPEN_LIBRARY,
            externalId = key.ifEmpty { title + firstPublishYear },
            title = title,
            subtitle = subtitle?.trim()?.takeIf { it.isNotEmpty() },
            authors = authorName.map { it.trim() }.filter { it.isNotEmpty() },
            description = null,
            publishedYear = firstPublishYear,
            languageCode = language.firstOrNull()?.let { iso1(it) },
            pageCount = numberOfPagesMedian?.takeIf { it > 0 },
            publisher = publisher.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" },
        )
    }

    private fun iso1(code: String): String? = when (code.lowercase()) {
        "rus" -> "ru"
        "eng" -> "en"
        "fre", "fra" -> "fr"
        "ger", "deu" -> "de"
        "spa" -> "es"
        else -> code.length.coerceAtMost(5).let { if (it == 2) code else null }
    }
}
