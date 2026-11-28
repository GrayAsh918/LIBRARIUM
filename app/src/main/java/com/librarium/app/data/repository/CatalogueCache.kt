package com.librarium.app.data.repository

import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.CatalogueCacheDao
import com.librarium.app.data.local.entity.CatalogueCacheEntity
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class CachedProviderPayload(
    val books: List<CatalogueBook> = emptyList(),
    val hasMore: Boolean = false,
)

data class CachedProviderPage(
    val provider: ExternalProvider,
    val books: List<CatalogueBook>,
    val hasMore: Boolean,
    val fetchedAt: Long,
) {
    fun isFresh(now: Long): Boolean = now - fetchedAt <= FRESH_MILLIS

    companion object {
        const val FRESH_MILLIS: Long = 7L * 24 * 60 * 60 * 1000
    }
}

/**
 * Seven-day cache of normalized catalogue results. Provider failures are never written here,
 * so a temporary outage cannot be mistaken for a successful empty search.
 */
@Singleton
class CatalogueCache @Inject constructor(
    private val dao: CatalogueCacheDao,
    private val json: Json,
    private val time: TimeProvider,
) {

    suspend fun read(queryKey: String, page: Int): Map<ExternalProvider, CachedProviderPage> {
        val rows = runCatching { dao.getForQuery(queryKey, page) }.getOrDefault(emptyList())
        return rows.mapNotNull { row -> row.toPage() }.associateBy { it.provider }
    }

    suspend fun write(
        provider: ExternalProvider,
        queryKey: String,
        page: Int,
        books: List<CatalogueBook>,
        hasMore: Boolean,
    ) {
        val payload = CachedProviderPayload(books = books, hasMore = hasMore)
        val encoded = runCatching {
            json.encodeToString(CachedProviderPayload.serializer(), payload)
        }.getOrNull() ?: return
        runCatching {
            dao.upsert(
                CatalogueCacheEntity(
                    provider = provider,
                    queryKey = queryKey,
                    page = page,
                    payload = encoded,
                    fetchedAt = time.nowEpochMs(),
                ),
            )
        }
    }

    suspend fun prune() {
        val cutoff = time.nowEpochMs() - RETENTION_MILLIS
        runCatching { dao.deleteOlderThan(cutoff) }
    }

    private fun CatalogueCacheEntity.toPage(): CachedProviderPage? {
        val payload = runCatching {
            json.decodeFromString(CachedProviderPayload.serializer(), payload)
        }.getOrNull() ?: return null
        return CachedProviderPage(
            provider = provider,
            books = payload.books,
            hasMore = payload.hasMore,
            fetchedAt = fetchedAt,
        )
    }

    private companion object {
        const val RETENTION_MILLIS: Long = 30L * 24 * 60 * 60 * 1000
    }
}
