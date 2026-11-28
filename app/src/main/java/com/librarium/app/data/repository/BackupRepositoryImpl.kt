package com.librarium.app.data.repository

import com.librarium.app.core.backup.BackupCodec
import androidx.room.withTransaction
import com.librarium.app.core.backup.BackupData
import com.librarium.app.core.backup.BackupZipper
import com.librarium.app.core.backup.ParsedBackup
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CollectionDao
import com.librarium.app.data.local.dao.CollectionItemDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.EditionDao
import com.librarium.app.data.local.dao.ExternalReferenceDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.dao.SeriesCatalogueItemDao
import com.librarium.app.data.local.dao.SeriesDao
import com.librarium.app.data.local.dao.SeriesWorkDao
import com.librarium.app.data.local.dao.WorkAuthorDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.domain.backup.BackupPreview
import com.librarium.app.domain.backup.BackupSummary
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.backup.ImportSummary
import com.librarium.app.domain.repository.BackupRepository
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val db: com.librarium.app.core.database.LibrariumDatabase,
    private val workDao: WorkDao,
    private val authorDao: AuthorDao,
    private val workAuthorDao: WorkAuthorDao,
    private val editionDao: EditionDao,
    private val coverDao: CoverDao,
    private val externalReferenceDao: ExternalReferenceDao,
    private val seriesDao: SeriesDao,
    private val seriesWorkDao: SeriesWorkDao,
    private val seriesCatalogueItemDao: SeriesCatalogueItemDao,
    private val collectionDao: CollectionDao,
    private val collectionItemDao: CollectionItemDao,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val coverStorage: CoverStorage,
    private val restorer: BackupRestorer,
    private val time: TimeProvider,
) : BackupRepository {

    override suspend fun exportTo(output: OutputStream): BackupSummary = withContext(Dispatchers.IO) {
        val data = db.withTransaction {
            BackupData(
                covers = coverDao.getAll(),
                works = workDao.getAll(),
                authors = authorDao.getAll(),
                workAuthors = workAuthorDao.getAll(),
                editions = editionDao.getAll(),
                series = seriesDao.getAll(),
                seriesWorks = seriesWorkDao.getAll(),
                seriesCatalogueItems = seriesCatalogueItemDao.getAll(),
                collections = collectionDao.getAll(),
                collectionItems = collectionItemDao.getAll(),
                readingRecords = recordDao.getAll(),
                readingSessions = sessionDao.getAll(),
                externalReferences = externalReferenceDao.getAll(),
            )
        }
        val coverFiles = buildMap {
            data.covers.forEach { cover ->
                coverStorage.readBytes(cover.relativePath)?.let { put(cover.relativePath, it) }
                val thumb = cover.thumbnailRelativePath
                if (thumb != null) {
                    coverStorage.readBytes(thumb)?.let { put(thumb, it) }
                }
            }
        }
        val dataBytes = BackupCodec.encode(data)
        val manifest = BackupCodec.manifest(dataBytes, time.nowEpochMs(), APP_VERSION, data)
        BackupZipper.write(output, BackupCodec.encodeManifest(manifest), dataBytes, coverFiles)
        BackupSummary(
            formatVersion = manifest.formatVersion,
            works = data.works.size,
            authors = data.authors.size,
            editions = data.editions.size,
            series = data.series.size,
            collections = data.collections.size,
            readingRecords = data.readingRecords.size,
            readingSessions = data.readingSessions.size,
            covers = data.covers.size,
            seriesCatalogueItems = data.seriesCatalogueItems.size,
        )
    }

    override suspend fun inspect(input: InputStream): BackupPreview = withContext(Dispatchers.IO) {
        val parsed = BackupZipper.read(input)
        parsed.toPreview()
    }

    override suspend fun restore(input: InputStream, mode: ImportMode): ImportSummary =
        withContext(Dispatchers.IO) {
            val parsed = BackupZipper.read(input)
            restorer.restore(parsed, mode)
        }

    private fun ParsedBackup.toPreview(): BackupPreview = BackupPreview(
        formatVersion = manifest.formatVersion,
        createdAtEpochMs = manifest.createdAtEpochMs,
        appVersion = manifest.appVersion,
        works = data.works.size,
        editions = data.editions.size,
        series = data.series.size,
        collections = data.collections.size,
        readingRecords = data.readingRecords.size,
        readingSessions = data.readingSessions.size,
        covers = data.covers.size,
        seriesCatalogueItems = data.seriesCatalogueItems.size,
    )

    private companion object {
        const val APP_VERSION = "0.1.0"
    }
}
