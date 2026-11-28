package com.librarium.app.domain.model

import kotlinx.serialization.Serializable

/** Identifies one provider record that contributed to a normalized result. */
@Serializable
data class CatalogueSource(
    val provider: ExternalProvider,
    val externalId: String,
    val url: String? = null,
)

/** Normalized catalogue result shared by all providers. It describes an edition candidate. */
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
) {
    val searchKey: String
        get() = listOfNotNull(
            isbn13?.takeIf { it.isNotBlank() },
            isbn10?.takeIf { it.isNotBlank() },
            title.trim().lowercase() + "|" + authors.firstOrNull().orEmpty().trim().lowercase(),
        ).first()

    fun allSources(): List<CatalogueSource> =
        if (sources.isEmpty()) listOf(CatalogueSource(provider, externalId)) else sources

    val stableKey: String
        get() = isbn13?.takeIf { it.isNotBlank() }
            ?: isbn10?.takeIf { it.isNotBlank() }
            ?: allSources().joinToString("|") { "${it.provider.name}:${it.externalId}" }
}
