package com.librarium.app.data.repository

import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.StopTimerResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private class FakeTimeProvider(
    var wall: Long = 1_700_000_000_000L,
    var elapsed: Long = 5_000L,
    var boot: Long? = 3L,
) : TimeProvider {
    override fun nowEpochMs(): Long = wall
    override fun nowInstant(): Instant = Instant.ofEpochMilli(wall)
    override fun currentZone(): ZoneId = ZoneId.of("Europe/Moscow")
    override fun today(): LocalDate = LocalDate.of(2026, 11, 28)
    override fun elapsedRealtimeMs(): Long = elapsed
    override fun bootCount(): Long? = boot
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReadingTimerControllerTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private val recordDao get() = db.readingRecordDao()
    private val sessionDao get() = db.readingSessionDao()

    private fun buildController(): ReadingTimerController {
        val editor = ReadingSessionEditor(recordDao, sessionDao, time, db)
        return ReadingTimerController(db, recordDao, sessionDao, editor, time)
    }

    private fun buildMutations(): ReadingStatusMutations =
        ReadingStatusMutations(db, recordDao, sessionDao, time)

    private suspend fun seedWorkAndRecord(): String {
        db.workDao().upsert(
            WorkEntity(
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
            ),
        )
        return buildMutations().startReading("w1", ReadingFormat.EBOOK)
    }

    @Test
    fun `timer persists as open session and restores after process death`() = runBlocking {
        val recordId = seedWorkAndRecord()
        buildController().start(recordId)
        assertNotNull(sessionDao.getOpenTimer())

        time.elapsed += 90_000
        time.wall += 90_000
        val evaluation = buildController().evaluate()
        assertEquals(90L, evaluation?.elapsedSeconds)
        assertEquals(false, evaluation?.requiresConfirmation)
    }

    @Test
    fun `stopping the timer stores duration and closes the session`() = runBlocking {
        val recordId = seedWorkAndRecord()
        buildController().start(recordId)
        time.elapsed += 61_000
        time.wall += 61_000
        val result = buildController().stop(null)
        assertTrue(result is StopTimerResult.Completed)
        assertEquals(61L, (result as StopTimerResult.Completed).durationSeconds)
        assertNull(sessionDao.getOpenTimer())
        assertEquals(61L, sessionDao.getForRecord(recordId).single().durationSeconds)
    }

    @Test
    fun `reboot requires confirmation instead of trusting wall clock`() = runBlocking {
        val recordId = seedWorkAndRecord()
        buildController().start(recordId)
        time.boot = 4L
        time.elapsed = 2_000L
        time.wall += 120_000L

        val result = buildController().stop(null)
        assertTrue(result is StopTimerResult.NeedsConfirmation)
        assertNotNull(sessionDao.getOpenTimer())

        val confirmed = buildController().stop(30 * 60L)
        assertTrue(confirmed is StopTimerResult.Completed)
        assertEquals(1_800L, sessionDao.getForRecord(recordId).single().durationSeconds)
    }


    @Test
    fun `second timer cannot start while one is open`() = runBlocking {
        val recordId = seedWorkAndRecord()
        val controller = buildController()
        controller.start(recordId)
        var failed = false
        try {
            controller.start(recordId)
        } catch (exception: DomainException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `manual session is stored as completed entry`() = runBlocking {
        val recordId = seedWorkAndRecord()
        val editor = ReadingSessionEditor(recordDao, sessionDao, time, db)
        editor.addManual(recordId, LocalDate.of(2026, 11, 20), 900)
        val session = sessionDao.getForRecord(recordId).single()
        assertEquals(900L, session.durationSeconds)
        assertEquals(com.librarium.app.domain.model.SessionEntryMode.MANUAL, session.entryMode)
        assertNull(session.openTimerKey)
    }

    @Test
    fun `completing a record closes active key and keeps sessions`() = runBlocking {
        val recordId = seedWorkAndRecord()
        buildController().start(recordId)
        time.elapsed += 30_000
        time.wall += 30_000
        buildController().stop(null)

        buildMutations().changeStatus(recordId, ReadingStatus.COMPLETED, LocalDate.of(2026, 11, 28))
        val record = requireNotNull(recordDao.getById(recordId))
        assertEquals(ReadingStatus.COMPLETED, record.status)
        assertNull(record.activeKey)
        assertEquals("2026-11-28", record.completedLocalDate)
        assertEquals(1, sessionDao.getForRecord(recordId).size)
    }

    @Test
    fun `invalid manual duration is rejected`() = runBlocking {
        val recordId = seedWorkAndRecord()
        var failed = false
        try {
            ReadingSessionEditor(recordDao, sessionDao, time, db)
                .addManual(recordId, LocalDate.of(2026, 11, 20), 0)
        } catch (exception: DomainException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `completion date before start date is rejected`() = runBlocking {
        val recordId = seedWorkAndRecord()
        var failed = false
        try {
            buildMutations().changeStatus(recordId, ReadingStatus.COMPLETED, LocalDate.of(2020, 1, 1))
        } catch (exception: DomainException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(ReadingStatus.IN_PROGRESS, requireNotNull(recordDao.getById(recordId)).status)
    }
}
