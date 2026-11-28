package com.librarium.app.data.remote

import com.librarium.app.data.repository.CachedProviderPage
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.ProviderSearchState
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider

/** Pure aggregation of provider outcomes and cached pages into the UI snapshot. */
object SearchSnapshotBuilder {

    fun build(
        query: String,
        normalizedQuery: String,
        page: Int,
        providers: List<BookSearchProvider>,
        outcomes: Map<ExternalProvider, ProviderSearchOutcome>,
        cache: Map<ExternalProvider, CachedProviderPage>,
        offline: Boolean,
        complete: Boolean,
    ): CatalogueSearchSnapshot {
        val states = providers.map { provider ->
            val outcome = outcomes[provider.provider]
            val cached = cache[provider.provider]
            when {
                outcome == null && cached == null -> ProviderSearchState(
                    provider = provider.provider,
                    status = if (offline) SearchProviderStatus.UNAVAILABLE else SearchProviderStatus.LOADING,
                )
                outcome == null && cached != null -> ProviderSearchState(
                    provider = provider.provider,
                    status = if (cached.books.isEmpty()) SearchProviderStatus.EMPTY else SearchProviderStatus.SUCCESS,
                    resultCount = cached.books.size,
                    fromCache = true,
                )
                outcome != null && (outcome.status == SearchProviderStatus.SUCCESS ||
                    outcome.status == SearchProviderStatus.EMPTY) -> ProviderSearchState(
                    provider = provider.provider,
                    status = outcome.status,
                    resultCount = outcome.books.size,
                )
                else -> {
                    val usableCache = cached?.books.orEmpty()
                    ProviderSearchState(
                        provider = provider.provider,
                        status = outcome?.status ?: SearchProviderStatus.LOADING,
                        resultCount = usableCache.size,
                        fromCache = usableCache.isNotEmpty(),
                        technicalMessage = outcome?.technicalMessage,
                    )
                }
            }
        }

        val collected = providers.flatMap { provider ->
            val outcome = outcomes[provider.provider]
            when {
                outcome == null -> cache[provider.provider]?.books.orEmpty()
                outcome.status == SearchProviderStatus.SUCCESS -> outcome.books
                outcome.status == SearchProviderStatus.EMPTY -> emptyList()
                else -> cache[provider.provider]?.books.orEmpty()
            }
        }

        val hasMore = providers.any { provider ->
            val outcome = outcomes[provider.provider]
            if (outcome == null || outcome.status != SearchProviderStatus.SUCCESS) {
                cache[provider.provider]?.hasMore == true
            } else {
                outcome.hasMore
            }
        }

        return CatalogueSearchSnapshot(
            query = query,
            normalizedQuery = normalizedQuery,
            page = page,
            books = SearchResultDeduplicator.merge(collected),
            providers = states,
            fromCache = states.any { it.fromCache },
            offline = offline,
            hasMore = hasMore,
            isComplete = complete,
        )
    }
}
