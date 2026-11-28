package com.librarium.app.domain.model

/** Normalized catalogue result shared by all providers. */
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
) {
    val searchKey: String
        get() = listOfNotNull(
            isbn13?.takeIf { it.isNotBlank() },
            isbn10?.takeIf { it.isNotBlank() },
            title.trim().lowercase() + "|" + authors.firstOrNull().orEmpty().trim().lowercase(),
        ).first()
}

data class CatalogueSearchResult(
    val books: List<CatalogueBook> = emptyList(),
    val failedProviders: List<ExternalProvider> = emptyList(),
) {
    val allProvidersFailed: Boolean
        get() = books.isEmpty() && failedProviders.isNotEmpty()
}
