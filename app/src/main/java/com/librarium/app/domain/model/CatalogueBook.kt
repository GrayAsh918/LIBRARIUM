package com.librarium.app.domain.model

import kotlinx.serialization.Serializable

/** Identifies one provider record that contributed to a normalized result. */
@Serializable
data class CatalogueSource(
    val provider: ExternalProvider,
    val externalId: String,
    val url: String? = null,
)

/** One concrete edition reported by a catalogue provider. */
@Serializable
data class CatalogueEdition(
    val provider: ExternalProvider,
    val externalId: String? = null,
    val title: String? = null,
    val publisher: String? = null,
    val year: Int? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val pageCount: Int? = null,
    val languageCode: String? = null,
    val coverUrl: String? = null,
    val sourceUrl: String? = null,
) {
    val identity: String
        get() = isbn13?.replace("-", "")?.takeIf { it.isNotBlank() }
            ?: isbn10?.replace("-", "")?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(externalId, title, year?.toString()).joinToString("|")
}

/** One external series/cycle attached to a catalogue Work. */
@Serializable
data class CatalogueSeriesLink(
    val provider: ExternalProvider,
    val externalId: String,
    val title: String?,
    val position: Int? = null,
)

/**
 * Normalized catalogue result. It represents one literary Work candidate and may carry several
 * editions. Provider-specific null values are preserved; nothing is invented.
 */
@Serializable
data class CatalogueBook(
    val provider: ExternalProvider,
    val externalId: String,
    val title: String,
    val subtitle: String?,
    val authors: List<String>,
    val description: String?,
    val publishedYear: Int?,
    val languageCode: String?,
    val pageCount: Int?,
    val publisher: String?,
    val isbn10: String?,
    val isbn13: String?,
    val coverUrl: String?,
    val sources: List<CatalogueSource> = emptyList(),
    val originalTitle: String? = null,
    val altTitles: List<String> = emptyList(),
    val workType: WorkType? = null,
    val editions: List<CatalogueEdition> = emptyList(),
    val seriesTitle: String? = null,
    val seriesExternalId: String? = null,
    val seriesPosition: Int? = null,
    val seriesLinks: List<CatalogueSeriesLink> = emptyList(),
) {
    val searchKey: String
        get() = listOfNotNull(
            isbn13?.takeIf { it.isNotBlank() },
            isbn10?.takeIf { it.isNotBlank() },
            title.trim().lowercase() + "|" + authors.firstOrNull().orEmpty().trim().lowercase(),
        ).first()

    fun allSources(): List<CatalogueSource> =
        if (sources.isEmpty()) listOf(CatalogueSource(provider, externalId)) else sources

    /** Editions plus the primary bibliographic data when it is not duplicated. */
    fun allEditions(): List<CatalogueEdition> {
        val implicit = implicitEdition()
        return (editions + listOfNotNull(implicit)).distinctBy { it.identity }
    }

    private fun implicitEdition(): CatalogueEdition? {
        val hasData = !isbn13.isNullOrBlank() || !isbn10.isNullOrBlank() ||
            !publisher.isNullOrBlank() || pageCount != null || !languageCode.isNullOrBlank()
        if (!hasData) return null
        return CatalogueEdition(
            provider = provider,
            externalId = null,
            title = title,
            publisher = publisher,
            year = publishedYear,
            isbn10 = isbn10,
            isbn13 = isbn13,
            pageCount = pageCount,
            languageCode = languageCode,
            coverUrl = coverUrl,
        )
    }

    val stableKey: String
        get() = isbn13?.takeIf { it.isNotBlank() }
            ?: isbn10?.takeIf { it.isNotBlank() }
            ?: allSources().joinToString("|") { "${it.provider.name}:${it.externalId}" }
}
