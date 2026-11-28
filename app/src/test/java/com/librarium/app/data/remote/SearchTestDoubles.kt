package com.librarium.app.data.remote

import com.librarium.app.core.diagnostics.CatalogueDiagnostics
import com.librarium.app.core.network.NetworkStatus
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeTimeProvider(
    var wall: Long = 1_700_000_000_000L,
) : TimeProvider {
    override fun nowEpochMs(): Long = wall
    override fun nowInstant(): Instant = Instant.ofEpochMilli(wall)
    override fun currentZone(): ZoneId = ZoneId.of("Europe/Moscow")
    override fun today(): LocalDate = LocalDate.of(2026, 11, 28)
    override fun elapsedRealtimeMs(): Long = wall
    override fun bootCount(): Long? = 1L

    fun advanceDays(days: Long) {
        wall += days * 24 * 60 * 60 * 1000
    }
}

class FakeNetworkStatus(var online: Boolean = true) : NetworkStatus {
    override fun isOnline(): Boolean = online
}

class RecordingDiagnostics : CatalogueDiagnostics {
    val entries = mutableListOf<String>()

    override fun providerResult(
        provider: ExternalProvider,
        status: SearchProviderStatus,
        httpCode: Int?,
        message: String?,
    ) {
        entries += "${provider.name}:$status:${httpCode ?: "-"}"
    }
}

class FakeBookProvider(
    override val provider: ExternalProvider,
    private val outcomes: List<ProviderSearchOutcome>,
    private val responseDelayMillis: Long = 0,
    override val timeoutMillis: Long = 2_000,
) : BookSearchProvider {

    var calls: Int = 0
        private set

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome {
        calls++
        if (responseDelayMillis > 0) delay(responseDelayMillis)
        val index = (calls - 1).coerceAtMost(outcomes.lastIndex)
        return outcomes[index].copy(provider = provider)
    }
}

fun sampleBook(
    provider: ExternalProvider = ExternalProvider.OPEN_LIBRARY,
    id: String = "OL1W",
    title: String = "Dune",
    author: String = "Frank Herbert",
    isbn13: String? = null,
): CatalogueBook = CatalogueBook(
    provider = provider,
    externalId = id,
    title = title,
    subtitle = null,
    authors = listOf(author),
    description = null,
    publishedYear = 1965,
    languageCode = "en",
    pageCount = null,
    publisher = null,
    isbn10 = null,
    isbn13 = isbn13,
    coverUrl = null,
    sources = listOf(CatalogueSource(provider, id)),
)

fun successOutcome(
    provider: ExternalProvider,
    books: List<CatalogueBook> = listOf(sampleBook(provider)),
    hasMore: Boolean = false,
): ProviderSearchOutcome = ProviderSearchOutcome(
    provider = provider,
    status = SearchProviderStatus.SUCCESS,
    books = books,
    hasMore = hasMore,
)

fun failureOutcome(
    provider: ExternalProvider,
    status: SearchProviderStatus = SearchProviderStatus.UNAVAILABLE,
): ProviderSearchOutcome = ProviderSearchOutcome(provider, status)
