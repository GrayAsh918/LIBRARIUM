package com.librarium.app.data.repository

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.backup.BackupData
import com.librarium.app.core.backup.BackupManifest
import com.librarium.app.core.backup.ParsedBackup
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SeriesCatalogueBackupTest : DatabaseTestBase() {

    private fun restorer(): BackupRestorer {
        val storage = CoverStorage(ApplicationProvider.getApplicationContext())
        val inserter = BackupInserter(
            db = db,
            workDao = db.workDao(),
            authorDao = db.authorDao(),
            workAuthorDao = db.workAuthorDao(),
            editionDao = db.editionDao(),
            coverDao = db.coverDao(),
            externalReferenceDao = db.externalReferenceDao(),
            seriesDao = db.seriesDao(),
            seriesWorkDao = db.seriesWorkDao(),
            seriesCatalogueItemDao = db.seriesCatalogueItemDao(),
            collectionDao = db.collectionDao(),
            collectionItemDao = db.collectionItemDao(),
            recordDao = db.readingRecordDao(),
            sessionDao = db.readingSessionDao(),
        )
        return BackupRestorer(
            workDao = db.workDao(),
            authorDao = db.authorDao(),
            editionDao = db.editionDao(),
            seriesDao = db.seriesDao(),
            seriesCatalogueItemDao = db.seriesCatalogueItemDao(),
            collectionDao = db.collectionDao(),
            coverDao = db.coverDao(),
            recordDao = db.readingRecordDao(),
            sessionDao = db.readingSessionDao(),
            coverStorage = storage,
            inserter = inserter,
        )
    }

    @Test
    fun `catalogue items and series external identity survive backup restore`() = runBlocking {
        val data = BackupData(
            formatVersion = 2,
            works = listOf(
                WorkEntity(
                    "w1", "Девять принцев Амбера", null, null, 1970, "ru", WorkType.NOVEL,
                    320, "девять", null, 1, 1,
                ),
            ),
            series = listOf(
                SeriesEntity(
                    "s1", "Хроники Амбера", null, null, 1, 1,
                    provider = ExternalProvider.FANTLAB, externalId = "series:72",
                ),
            ),
            seriesCatalogueItems = listOf(
                SeriesCatalogueItemEntity(
                    id = "ci1", seriesId = "s1", provider = ExternalProvider.FANTLAB,
                    externalId = "work:18", title = "Девять принцев Амбера",
                    authors = "Роджер Желязны", position = 1.0, positionLabel = "1",
                    year = 1970, workId = "w1", status = SeriesCatalogueStatus.AVAILABLE,
                    lastUpdatedAt = 1,
                ),
            ),
        )
        val parsed = ParsedBackup(
            manifest = BackupManifest(2, 1, "test", "sha"),
            data = data,
            coverFiles = emptyMap(),
        )

        restorer().restore(parsed, ImportMode.REPLACE)

        val restoredSeries = db.seriesDao().getAll().single()
        assertEquals("series:72", restoredSeries.externalId)
        val item = db.seriesCatalogueItemDao().getForSeries("s1").single()
        assertEquals("w1", item.workId)
        assertEquals("work:18", item.externalId)
        assertEquals(1, db.workDao().getAll().size)
    }
}
