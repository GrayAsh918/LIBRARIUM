package com.librarium.app.data.remote

import com.librarium.app.domain.model.CatalogueBook
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface BookCatalogueProvider {
    val provider: com.librarium.app.domain.model.ExternalProvider
    suspend fun search(query: String): Result<List<CatalogueBook>>
}

@Serializable
data class GoogleBooksResponse(
    val items: List<GoogleVolume> = emptyList(),
)

@Serializable
data class GoogleVolume(
    val id: String = "",
    val volumeInfo: GoogleVolumeInfo = GoogleVolumeInfo(),
)

@Serializable
data class GoogleVolumeInfo(
    val title: String = "",
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val description: String? = null,
    val publishedDate: String? = null,
    val pageCount: Int? = null,
    val language: String? = null,
    val publisher: String? = null,
    val industryIdentifiers: List<GoogleIdentifier> = emptyList(),
    val imageLinks: GoogleImageLinks? = null,
)

@Serializable
data class GoogleIdentifier(
    val type: String = "",
    val identifier: String = "",
)

@Serializable
data class GoogleImageLinks(
    val thumbnail: String? = null,
    val smallThumbnail: String? = null,
)

@Serializable
data class OpenLibraryResponse(
    val docs: List<OpenLibraryDoc> = emptyList(),
)

@Serializable
data class OpenLibraryDoc(
    val key: String = "",
    val title: String = "",
    val subtitle: String? = null,
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    val isbn: List<String> = emptyList(),
    @SerialName("cover_i") val coverId: Long? = null,
    val language: List<String> = emptyList(),
    @SerialName("number_of_pages_median") val numberOfPagesMedian: Int? = null,
    val publisher: List<String> = emptyList(),
)
