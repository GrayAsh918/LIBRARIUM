package com.librarium.app.data.remote

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.core.diagnostics.CatalogueDiagnostics
import com.librarium.app.core.network.NetworkStatus
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.repository.CatalogueCache
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.ProviderSearchState
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs independent providers concurrently, emits partial results as soon as each answers,
 * uses per-provider timeouts/retries, cancels with the collector (ViewModels use collectLatest),
 * and falls back to the seven-day cache.
 */
@Singleton
class SearchCoordinator @Inject constructor(
    private val providers: @JvmSuppressWildcards List<BookSearchProvider>,
    private val cache: CatalogueCache,
    private val networkStatus: NetworkStatus,
    private val diagnostics: CatalogueDiagnostics,
    private val time: TimeProvider,
) {

    fun search(query: String, page: Int = 0): Flow<CatalogueSearchSnapshot> = channelFlow {
        val trimmed = query.trim()
        val normalized = normalizeQuery(trimmed)
        if (normalized.isEmpty()) {
            send(
                CatalogueSearchSnapshot(
                    query = trimmed,
                    normalizedQuery = normalized,
                    page = page,
                    providers = providers.map { ProviderSearchState(it.provider, SearchProviderStatus.EMPTY) },
                    isComplete = true,
                ),
            )
            return@channelFlow
        }

        val cached = cache.read(normalized, page)
        val offline = !networkStatus.isOnline()
        val now = time.nowEpochMs()
        val usableCache = if (offline) cached else cached.filterValues { it.isFresh(now) }

        if (usableCache.isNotEmpty()) {
            send(
                SearchSnapshotBuilder.build(
                    query = trimmed,
                    normalizedQuery = normalized,
                    page = page,
                    providers = providers,
                    outcomes = emptyMap(),
                    cache = usableCache,
                    offline = offline,
                    complete = false,
                ),
            )
        }

        if (offline) {
            send(
                SearchSnapshotBuilder.build(
                    query = trimmed,
                    normalizedQuery = normalized,
                    page = page,
                    providers = providers,
                    outcomes = emptyMap(),
                    cache = usableCache,
                    offline = true,
                    complete = true,
                ),
            )
            return@channelFlow
        }

        send(
            SearchSnapshotBuilder.build(
                query = trimmed,
                normalizedQuery = normalized,
                page = page,
                providers = providers,
                outcomes = emptyMap(),
                cache = usableCache,
                offline = false,
                complete = false,
            ),
        )

        val outcomes = ConcurrentHashMap<ExternalProvider, ProviderSearchOutcome>()
        supervisorScope {
            providers.forEach { provider ->
                launch {
                    val outcome = execute(provider, normalized, page)
                    outcomes[provider.provider] = outcome
                    if (outcome.status == SearchProviderStatus.SUCCESS ||
                        outcome.status == SearchProviderStatus.EMPTY
                    ) {
                        cache.write(
                            provider = provider.provider,
                            queryKey = normalized,
                            page = page,
                            books = outcome.books,
                            hasMore = outcome.hasMore,
                        )
                    } else {
                        diagnostics.providerResult(
                            provider = provider.provider,
                            status = outcome.status,
                            httpCode = outcome.httpCode,
                            message = outcome.technicalMessage,
                        )
                    }
                    send(
                        SearchSnapshotBuilder.build(
                            query = trimmed,
                            normalizedQuery = normalized,
                            page = page,
                            providers = providers,
                            outcomes = outcomes,
                            cache = usableCache,
                            offline = false,
                            complete = outcomes.size == providers.size,
                        ),
                    )
                }
            }
        }

        send(
            SearchSnapshotBuilder.build(
                query = trimmed,
                normalizedQuery = normalized,
                page = page,
                providers = providers,
                outcomes = outcomes,
                cache = usableCache,
                offline = false,
                complete = true,
            ),
        )
        runCatching { cache.prune() }
    }

    private suspend fun execute(
        provider: BookSearchProvider,
        query: String,
        page: Int,
    ): ProviderSearchOutcome {
        var attempt = 0
        while (true) {
            val outcome = try {
                withTimeout(provider.timeoutMillis) { provider.search(query, page) }
            } catch (timeout: TimeoutCancellationException) {
                ProviderSearchOutcome(provider.provider, SearchProviderStatus.TIMEOUT)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                unexpectedFailure(provider.provider, throwable)
            }
            val retryable = outcome.status == SearchProviderStatus.UNAVAILABLE ||
                outcome.status == SearchProviderStatus.TIMEOUT
            if (!retryable || attempt >= 1) return outcome
            attempt++
            delay(RETRY_DELAY_MILLIS)
        }
    }

    private fun normalizeQuery(query: String): String = normalizeForMatch(query)

    private companion object {
        const val RETRY_DELAY_MILLIS = 400L
    }
}

