package com.librarium.app.domain.catalogue

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.ExternalProvider

enum class SearchProviderStatus {
    LOADING,
    SUCCESS,
    EMPTY,
    UNAVAILABLE,
    RATE_LIMITED,
    TIMEOUT,
}

data class ProviderSearchOutcome(
    val provider: ExternalProvider,
    val status: SearchProviderStatus,
    val books: List<CatalogueBook> = emptyList(),
    val hasMore: Boolean = false,
    val httpCode: Int? = null,
    val technicalMessage: String? = null,
)

data class ProviderSearchState(
    val provider: ExternalProvider,
    val status: SearchProviderStatus,
    val resultCount: Int = 0,
    val fromCache: Boolean = false,
    val technicalMessage: String? = null,
)

data class CatalogueSearchSnapshot(
    val query: String,
    val normalizedQuery: String,
    val page: Int = 0,
    val books: List<CatalogueBook> = emptyList(),
    val providers: List<ProviderSearchState> = emptyList(),
    val fromCache: Boolean = false,
    val offline: Boolean = false,
    val hasMore: Boolean = false,
    val isComplete: Boolean = false,
) {
    val allProvidersUnavailable: Boolean
        get() = books.isEmpty() && providers.isNotEmpty() &&
            providers.none {
                it.status == SearchProviderStatus.SUCCESS ||
                    it.status == SearchProviderStatus.EMPTY ||
                    it.status == SearchProviderStatus.LOADING
            }
}
