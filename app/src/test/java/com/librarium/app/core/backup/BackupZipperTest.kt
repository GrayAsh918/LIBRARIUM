package com.librarium.app.core.backup

import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.WorkType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BackupZipperTest {

    private val cover = CoverEntity(
        id = "cover1",
        relativePath = "covers/cover1.jpg",
        thumbnailRelativePath = "covers/cover1_thumb.jpg",
        mimeType = "image/jpeg",
        width = 600,
        height = 900,
        sha256 = "abc",
        sourceProvider = null,
        sourceUrl = null,
        createdAt = 0,
    )

    private val work = WorkEntity(
        id = "w1",
        title = "Девять принцев Амбера",
        subtitle = null,
        description = null,
        publicationYear = 1970,
        languageCode = "ru",
        workType = WorkType.NOVEL,
        pageCount = null,
        sortTitle = "девять принцев амбера",
        coverId = "cover1",
        createdAt = 0,
        updatedAt = 0,
    )

    private fun data(): BackupData = BackupData(
        covers = listOf(cover),
        works = listOf(work),
        authors = listOf(AuthorEntity("a1", "Роджер Желязны", "роджер желязны")),
        workAuthors = listOf(WorkAuthorEntity("w1", "a1", 0)),
        series = listOf(
            SeriesEntity(
                id = "s1", name = "Хроники Амбера", description = null, coverId = "cover1",
                createdAt = 0, updatedAt = 0,
            ),
        ),
        seriesCatalogueItems = listOf(
            SeriesCatalogueItemEntity(
                id = "ci1", seriesId = "s1", provider = com.librarium.app.domain.model.ExternalProvider.FANTLAB,
                externalId = "work:18", title = "Девять принцев Амбера", authors = "Роджер Желязны",
                position = 1.0, positionLabel = "1", year = 1970, coverId = "cover1", workId = "w1",
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 0,
            ),
        ),
        readingRecords = listOf(
            ReadingRecordEntity(
                id = "r1",
                workId = "w1",
                editionId = null,
                format = ReadingFormat.EBOOK,
                status = ReadingStatus.COMPLETED,
                startedAtEpochMs = 0,
                completedAtEpochMs = 1,
                startedLocalDate = "2026-11-01",
                startedZoneId = "Europe/Moscow",
                completedLocalDate = "2026-11-05",
                completedZoneId = "Europe/Moscow",
                activeKey = null,
                createdAt = 0,
                updatedAt = 0,
            ),
        ),
        readingSessions = listOf(
            ReadingSessionEntity(
                id = "s1",
                readingRecordId = "r1",
                entryMode = SessionEntryMode.MANUAL,
                state = SessionState.COMPLETED,
                startedAtEpochMs = null,
                endedAtEpochMs = null,
                sessionDate = "2026-11-02",
                zoneId = "Europe/Moscow",
                durationSeconds = 3_600,
                startedElapsedRealtimeMs = null,
                bootCountAtStart = null,
                openTimerKey = null,
                createdAt = 0,
                updatedAt = 0,
            ),
        ),
    )

    private fun writeArchive(data: BackupData, coverFiles: Map<String, ByteArray>): ByteArray {
        val bytes = BackupCodec.encode(data)
        val manifest = BackupCodec.manifest(bytes, 123L, "0.1.0", data)
        val output = ByteArrayOutputStream()
        BackupZipper.write(output, BackupCodec.encodeManifest(manifest), bytes, coverFiles)
        return output.toByteArray()
    }

    @Test
    fun `archive roundtrip keeps data and cover files`() {
        val coverFiles = mapOf(
            cover.relativePath to byteArrayOf(1, 2, 3, 4),
            requireNotNull(cover.thumbnailRelativePath) to byteArrayOf(5, 6),
        )
        val archive = writeArchive(data(), coverFiles)
        val parsed = BackupZipper.read(ByteArrayInputStream(archive))
        assertEquals(1, parsed.data.works.size)
        assertEquals("Девять принцев Амбера", parsed.data.works.first().title)
        assertEquals(1, parsed.data.readingSessions.size)
        assertEquals(1, parsed.data.seriesCatalogueItems.size)
        assertEquals("s1", parsed.data.seriesCatalogueItems.single().seriesId)
        assertEquals(BackupCodec.FORMAT_VERSION, parsed.manifest.formatVersion)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), parsed.coverFiles[cover.relativePath])
    }

    @Test
    fun `tampered data checksum is rejected`() {
        val data = data()
        val bytes = BackupCodec.encode(data)
        val manifest = BackupCodec.manifest(bytes, 1L, null, data).copy(dataSha256 = "broken")
        val output = ByteArrayOutputStream()
        BackupZipper.write(output, BackupCodec.encodeManifest(manifest), bytes, emptyMap())
        val archive = output.toByteArray()
        assertThrows(DomainException::class.java) {
            BackupZipper.read(ByteArrayInputStream(archive))
        }
    }

    @Test
    fun `unsupported archive version is rejected`() {
        val data = data()
        val bytes = BackupCodec.encode(data)
        val manifest = BackupCodec.manifest(bytes, 1L, null, data).copy(formatVersion = 99)
        val output = ByteArrayOutputStream()
        BackupZipper.write(output, BackupCodec.encodeManifest(manifest), bytes, emptyMap())
        val archive = output.toByteArray()
        assertThrows(DomainException::class.java) {
            BackupZipper.read(ByteArrayInputStream(archive))
        }
    }
}
