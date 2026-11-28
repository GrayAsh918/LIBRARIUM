package com.librarium.app.data.repository

import com.librarium.app.core.backup.ParsedBackup
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.backup.ImportSummary
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.SessionState
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Restores a parsed backup archive with safe identifier remapping. */
@Singleton
class BackupRestorer @Inject constructor(
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val editionDao: EditionDao,
    private val seriesDao: SeriesDao,
    private val seriesCatalogueItemDao: SeriesCatalogueItemDao,
    private val collectionDao: CollectionDao,
    private val coverDao: CoverDao,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val coverStorage: CoverStorage,
    private val inserter: BackupInserter,
) {

    suspend fun restore(parsed: ParsedBackup, mode: ImportMode): ImportSummary {
        val data = parsed.data
        val existingWorkIds = workDao.getAll().map { it.id }.toSet()
        val existingAuthors = authorDao.getAll()
        val existingAuthorByNormalized = existingAuthors.associate { it.normalizedName to it.id }
        val existingAuthorIds = existingAuthors.map { it.id }.toSet()
        val existingEditionIds = editionDao.getAll().map { it.id }.toSet()
        val existingSeriesIds = seriesDao.getAll().map { it.id }.toSet()
        val existingCatalogueItemIds = seriesCatalogueItemDao.getAll().map { it.id }.toSet()
        val existingCollectionIds = collectionDao.getAll().map { it.id }.toSet()
        val existingRecordIds = recordDao.getAll().map { it.id }.toSet()
        val existingSessionIds = sessionDao.getAll().map { it.id }.toSet()
        val existingCovers = coverDao.getAll()

        val coverMap = mutableMapOf<String, String>()
        val newCovers = mutableListOf<CoverEntity>()
        val createdFiles = mutableListOf<String>()

        data.covers.forEach { cover ->
            val medium = parsed.coverFiles[cover.relativePath]
                ?: throw DomainException(DomainError.BACKUP_INVALID, "Cover file missing: ${cover.relativePath}")
            val thumbnailPath = cover.thumbnailRelativePath
            val thumbnail = if (thumbnailPath != null) {
                parsed.coverFiles[thumbnailPath]
                    ?: throw DomainException(DomainError.BACKUP_INVALID, "Cover thumbnail missing: $thumbnailPath")
            } else {
                null
            }
            val reusable = if (mode == ImportMode.MERGE) {
                cover.sha256?.let { sha -> existingCovers.firstOrNull { it.sha256 == sha } }
            } else {
                null
            }
            if (reusable != null) {
                coverMap[cover.id] = reusable.id
            } else {
                val (path, thumbPath) = coverStorage.storeImported(medium, thumbnail)
                createdFiles.add(path)
                thumbPath?.let { createdFiles.add(it) }
                val newId = if (mode == ImportMode.REPLACE) cover.id else UUID.randomUUID().toString()
                coverMap[cover.id] = newId
                newCovers.add(cover.copy(id = newId, relativePath = path, thumbnailRelativePath = thumbPath))
            }
        }

        fun remapId(oldId: String, exists: Boolean): String =
            if (mode == ImportMode.MERGE && exists) UUID.randomUUID().toString() else oldId

        val seriesMap = data.series.associate { series ->
            val existingExternal = if (mode == ImportMode.MERGE) {
                series.provider?.let { provider ->
                    series.externalId?.let { externalId -> seriesDao.findByExternal(provider, externalId) }
                }
            } else {
                null
            }
            series.id to (existingExternal?.id ?: remapId(series.id, series.id in existingSeriesIds))
        }
        val catalogueItemMap = data.seriesCatalogueItems.associate { item ->
            val mappedSeriesId = seriesMap[item.seriesId]
            val existing = mappedSeriesId?.let {
                seriesCatalogueItemDao.find(it, item.provider, item.externalId)
            }
            item.id to (existing?.id ?: remapId(item.id, item.id in existingCatalogueItemIds))
        }

        val maps = RestoreMaps(
            covers = coverMap,
            works = data.works.associate { it.id to remapId(it.id, it.id in existingWorkIds) },
            authors = data.authors.associate { author ->
                val byName = if (mode == ImportMode.MERGE) existingAuthorByNormalized[author.normalizedName] else null
                author.id to (byName ?: remapId(author.id, author.id in existingAuthorIds))
            },
            editions = data.editions.associate { it.id to remapId(it.id, it.id in existingEditionIds) },
            series = seriesMap,
            catalogueItems = catalogueItemMap,
            collections = data.collections.associate { it.id to remapId(it.id, it.id in existingCollectionIds) },
            records = data.readingRecords.associate { it.id to remapId(it.id, it.id in existingRecordIds) },
            sessions = data.readingSessions
                .filter { it.state != SessionState.OPEN }
                .associate { it.id to remapId(it.id, it.id in existingSessionIds) },
        )

        try {
            inserter.insert(data, maps, newCovers, mode)
        } catch (exception: Exception) {
            coverStorage.deleteFiles(*createdFiles.toTypedArray())
            throw exception
        }

        if (mode == ImportMode.REPLACE) {
            existingCovers.forEach { cover ->
                coverStorage.deleteFiles(cover.relativePath, cover.thumbnailRelativePath)
            }
        }

        return ImportSummary(
            mode = mode,
            worksImported = data.works.size,
            worksSkipped = 0,
            coversImported = newCovers.size,
            sessionsSkipped = data.readingSessions.count { it.state == SessionState.OPEN },
        )
    }
}
