package com.librarium.app.data.local

import android.database.sqlite.SQLiteConstraintException
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingRecordsDatabaseTest : DatabaseTestBase() {

    private fun record(
        id: String,
        status: ReadingStatus,
        activeKey: String?,
        format: ReadingFormat = ReadingFormat.EBOOK,
        completedAt: Long? = null,
    ) = ReadingRecordEntity(
        id = id,
        workId = "w1",
        editionId = null,
        format = format,
        status = status,
        startedAtEpochMs = 1_000,
        completedAtEpochMs = completedAt,
        startedLocalDate = "2026-11-01",
        startedZoneId = "Europe/Moscow",
        completedLocalDate = completedAt?.let { "2026-11-10" },
        completedZoneId = completedAt?.let { "Europe/Moscow" },
        activeKey = activeKey,
        createdAt = 0,
        updatedAt = 0,
    )

    private fun work() = WorkEntity(
        id = "w1",
        title = "Девять принцев Амбера",
        subtitle = null,
        description = null,
        publicationYear = null,
        languageCode = null,
        workType = WorkType.NOVEL,
        pageCount = null,
        sortTitle = "девять принцев амбера",
        coverId = null,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `only one unfinished record per work is allowed`() = runBlocking {
        db.workDao().upsert(work())
        db.readingRecordDao().upsert(record("r1", ReadingStatus.IN_PROGRESS, "w1"))
        var failed = false
        try {
            db.readingRecordDao().insert(record("r2", ReadingStatus.PLANNED, "w1"))
        } catch (exception: SQLiteConstraintException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals("r1", db.readingRecordDao().getActiveForWork("w1")?.id)
    }

    @Test
    fun `re-read creates a second completed record`() = runBlocking {
        db.workDao().upsert(work())
        db.readingRecordDao().upsert(record("r1", ReadingStatus.COMPLETED, null, completedAt = 2_000))
        db.readingRecordDao().upsert(record("r2", ReadingStatus.IN_PROGRESS, "w1"))
        assertEquals(2, db.readingRecordDao().getForWork("w1").size)
        assertEquals("r2", db.readingRecordDao().getActiveForWork("w1")?.id)
    }

    @Test
    fun `deleting a work cascades records sessions and memberships`() = runBlocking {
        db.workDao().upsert(work())
        db.readingRecordDao().upsert(record("r1", ReadingStatus.IN_PROGRESS, "w1"))
        db.readingSessionDao().upsert(
            ReadingSessionEntity(
                id = "s1",
                readingRecordId = "r1",
                entryMode = SessionEntryMode.MANUAL,
                state = SessionState.COMPLETED,
                startedAtEpochMs = null,
                endedAtEpochMs = null,
                sessionDate = "2026-11-10",
                zoneId = "Europe/Moscow",
                durationSeconds = 600,
                startedElapsedRealtimeMs = null,
                bootCountAtStart = null,
                openTimerKey = null,
                createdAt = 0,
                updatedAt = 0,
            ),
        )
        db.workDao().deleteById("w1")
        assertEquals(0, db.readingRecordDao().getAll().size)
        assertEquals(0, db.readingSessionDao().getAll().size)
    }

    @Test
    fun `only one open timer can exist globally`() = runBlocking {
        db.workDao().upsert(work())
        db.readingRecordDao().upsert(record("r1", ReadingStatus.IN_PROGRESS, "w1"))
        db.readingSessionDao().upsert(openSession("s1", "r1"))
        var failed = false
        try {
            db.readingSessionDao().insert(openSession("s2", "r1"))
        } catch (exception: SQLiteConstraintException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals("s1", db.readingSessionDao().getOpenTimer()?.id)
    }

    @Test
    fun `sessions survive record update and can be aggregated`() = runBlocking {
        db.workDao().upsert(work())
        db.readingRecordDao().upsert(record("r1", ReadingStatus.IN_PROGRESS, "w1"))
        db.readingSessionDao().upsert(openSession("s1", "r1").copy(state = SessionState.COMPLETED, openTimerKey = null, durationSeconds = 300))
        db.readingSessionDao().upsert(openSession("s2", "r1").copy(state = SessionState.COMPLETED, openTimerKey = null, durationSeconds = 900))
        assertEquals(2, db.readingSessionDao().getForRecord("r1").size)
        assertEquals(1_200L, db.readingSessionDao().getForRecord("r1").sumOf { it.durationSeconds })
    }

    private fun openSession(id: String, recordId: String) = ReadingSessionEntity(
        id = id,
        readingRecordId = recordId,
        entryMode = SessionEntryMode.TIMER,
        state = SessionState.OPEN,
        startedAtEpochMs = 1_000,
        endedAtEpochMs = null,
        sessionDate = "2026-11-10",
        zoneId = "Europe/Moscow",
        durationSeconds = 0,
        startedElapsedRealtimeMs = 1_000,
        bootCountAtStart = 1,
        openTimerKey = "GLOBAL",
        createdAt = 0,
        updatedAt = 0,
    )
}
