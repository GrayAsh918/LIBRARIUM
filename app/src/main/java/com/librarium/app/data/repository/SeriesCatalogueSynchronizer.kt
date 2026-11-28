package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.mapper.toEntity
import com.librarium.app.data.remote.SeriesCatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface SeriesSyncScheduler {
    fun schedule(seriesId: String, cycleId: Int)
}

/**
 * Synchronizes a FantLab cycle into SeriesCatalogueItem rows independently of the user's library.
 * A failed cycle request never rolls back a book import; existing items are preserved.
 */
@Singleton
class SeriesCatalogueSynchronizer @Inject constructor(
    private val db: LibrariumDatabase,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val catalogueItemDao: SeriesCatalogueItemDao,
    private val externalReferenceDao: ExternalReferenceDao,
    private val workDao: WorkDao,
    private val coverDao: CoverDao,
    private val coverStorage: CoverStorage,
    private val source: SeriesCatalogueSource,
    private val client: OkHttpClient,
    private val json: Json,
    private val time: TimeProvider,
) : SeriesSyncScheduler {
    private val scope = kotlinx.coroutines.CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun schedule(seriesId: String, cycleId: Int) {
        scope.launch { sync(seriesId, cycleId) }
    }

    suspend fun sync(seriesId: String, cycleId: Int) {
        val series = seriesDao.getById(seriesId) ?: return
        val now = time.nowEpochMs()
        seriesDao.upsert(
            series.copy(
                syncStatus = SeriesSyncStatus.LOADING,
                lastSyncAttemptAt = now,
                updatedAt = now,
            ),
        )
        val result = try {
            source.fetchCycle(cycleId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            null
        }
        if (result == null || (result.items.isEmpty() && !result.complete)) {
            seriesDao.upsert(
                series.copy(
                    syncStatus = SeriesSyncStatus.FAILED,
                    lastSyncAttemptAt = now,
                    updatedAt = now,
                ),
            )
            return
        }

        val savedItems = mutableListOf<SeriesCatalogueItemEntity>()
        db.withTransaction {
            var nextPosition = (
                catalogueItemDao.getForSeries(seriesId)
                    .filter { it.status != SeriesCatalogueStatus.MISSING }
                    .mapNotNull { it.position }.maxOrNull() ?: 0.0
                ) + 1.0
            result.items.forEach { item ->
                val existing = catalogueItemDao.find(seriesId, ExternalProvider.FANTLAB, item.externalId)
                // MISSING is a user-removed tombstone: FantLab must not bring the book back.
                if (existing?.status == SeriesCatalogueStatus.MISSING) return@forEach
                val referencedWorkId = externalReferenceDao.find(ExternalProvider.FANTLAB, item.externalId)
                    ?.workId
                    ?.takeIf { workId -> workDao.getById(workId) != null }
                val manualItemForWork = referencedWorkId?.let { workId ->
                    catalogueItemDao.getForWork(workId).firstOrNull {
                        it.seriesId == seriesId && it.provider != ExternalProvider.FANTLAB &&
                            it.status != SeriesCatalogueStatus.MISSING
                    }
                }
                if (manualItemForWork != null) return@forEach
                val workId = existing?.workId ?: referencedWorkId
                val entity = SeriesCatalogueItemEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    seriesId = seriesId,
                    provider = ExternalProvider.FANTLAB,
                    externalId = item.externalId,
                    title = item.title,
                    originalTitle = item.originalTitle,
                    altTitles = encodeAltTitles(item.altTitles),
                    authors = item.authors,
                    position = existing?.position ?: nextPosition.also { nextPosition += 1.0 },
                    positionLabel = existing?.positionLabel ?: item.position.toString(),
                    year = item.year,
                    description = item.description,
                    imageUrl = item.coverUrl,
                    coverId = existing?.coverId,
                    workId = workId,
                    status = item.status,
                    lastUpdatedAt = now,
                    lastAttemptAt = now,
                )
                catalogueItemDao.upsert(entity)
                savedItems += entity
                if (workId != null) linkExistingWork(seriesId, workId, entity, now)
            }
            seriesDao.upsert(
                series.copy(
                    name = result.title?.takeIf { it.isNotBlank() } ?: series.name,
                    syncStatus = if (result.complete) SeriesSyncStatus.COMPLETE else SeriesSyncStatus.PARTIAL,
                    lastSyncedAt = now,
                    lastSyncAttemptAt = now,
                    updatedAt = now,
                ),
            )
        }
        downloadCovers(savedItems)
    }

    private suspend fun linkExistingWork(
        seriesId: String,
        workId: String,
        item: SeriesCatalogueItemEntity,
        now: Long,
    ) {
        val already = seriesWorkDao.getForWork(workId).any { it.seriesId == seriesId }
        if (already) return
        seriesWorkDao.upsert(
            SeriesWorkEntity(
                seriesId = seriesId,
                workId = workId,
                position = item.position ?: (seriesWorkDao.maxPosition(seriesId) + 1.0),
                positionLabel = item.positionLabel,
                addedAt = now,
            ),
        )
    }

    private suspend fun downloadCovers(items: List<SeriesCatalogueItemEntity>) {
        val pending = items.filter { it.coverId == null && !it.imageUrl.isNullOrBlank() }
        if (pending.isEmpty()) return
        val semaphore = Semaphore(3)
        coroutineScope {
            pending.map { item ->
                async {
                    semaphore.withPermit {
                        try {
                            downloadCover(item)?.let { coverId ->
                                val latest = catalogueItemDao.getById(item.id) ?: item
                                catalogueItemDao.upsert(latest.copy(coverId = coverId))
                            }
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (throwable: Throwable) {
                            // A cover is optional; the item remains available with a placeholder.
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun downloadCover(item: SeriesCatalogueItemEntity): String? {
        val url = item.imageUrl?.takeIf { it.isNotBlank() } ?: return null
        val request = Request.Builder().url(url).get().build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body ?: return@use null
            val bytes = body.bytes()
            if (bytes.size > MAX_COVER_BYTES) return@use null
            val draft = coverStorage.importFromBytes(
                bytes = bytes,
                sourceProvider = ExternalProvider.FANTLAB.name,
                sourceUrl = url,
            )
            val id = UUID.randomUUID().toString()
            coverDao.upsert(draft.toEntity(id, time.nowEpochMs()))
            id
        }
    }

    private fun encodeAltTitles(values: List<String>): String? =
        values.takeIf { it.isNotEmpty() }?.let {
            json.encodeToString(ListSerializer(String.serializer()), it)
        }

    private companion object {
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
    }
}

