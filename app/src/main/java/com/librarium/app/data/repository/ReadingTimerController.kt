package com.librarium.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.reading.TimerEvaluation
import com.librarium.app.domain.reading.TimerRules
import com.librarium.app.domain.reading.TimerSnapshot
import com.librarium.app.domain.repository.StopTimerResult
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistent reading timer. The timer is an OPEN row in `reading_sessions`, so it survives
 * process death. A unique key on the open row guarantees a single timer globally.
 */
@Singleton
class ReadingTimerController @Inject constructor(
    private val db: LibrariumDatabase,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val sessionEditor: ReadingSessionEditor,
    private val time: TimeProvider,
) {

    suspend fun start(recordId: String): String = try {
        db.withTransaction {
            val record = recordDao.getById(recordId) ?: throw DomainException(DomainError.RECORD_NOT_FOUND)
            if (record.format != ReadingFormat.EBOOK) throw DomainException(DomainError.RECORD_NOT_EBOOK)
            if (record.status != ReadingStatus.IN_PROGRESS) {
                throw DomainException(DomainError.INVALID_STATUS_TRANSITION)
            }
            if (sessionDao.getOpenTimer() != null) throw DomainException(DomainError.TIMER_ALREADY_RUNNING)

            val now = time.nowEpochMs()
            val id = UUID.randomUUID().toString()
            sessionDao.insert(
                ReadingSessionEntity(
                    id = id,
                    readingRecordId = recordId,
                    entryMode = SessionEntryMode.TIMER,
                    state = SessionState.OPEN,
                    startedAtEpochMs = now,
                    endedAtEpochMs = null,
                    sessionDate = time.today().toString(),
                    zoneId = time.currentZone().id,
                    durationSeconds = 0,
                    startedElapsedRealtimeMs = time.elapsedRealtimeMs(),
                    bootCountAtStart = time.bootCount(),
                    openTimerKey = OPEN_TIMER_KEY,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            id
        }
    } catch (exception: SQLiteConstraintException) {
        throw DomainException(DomainError.TIMER_ALREADY_RUNNING, cause = exception)
    }

    suspend fun stop(confirmedSeconds: Long?): StopTimerResult = db.withTransaction {
        val session = sessionDao.getOpenTimer() ?: throw DomainException(DomainError.TIMER_NOT_FOUND)
        val evaluation = evaluateSession(session)

        if (evaluation.requiresConfirmation && confirmedSeconds == null) {
            return@withTransaction StopTimerResult.NeedsConfirmation(
                sessionId = session.id,
                candidateSeconds = evaluation.elapsedSeconds,
                anomaly = requireNotNull(evaluation.anomaly),
            )
        }

        val seconds = confirmedSeconds ?: evaluation.elapsedSeconds
        if (seconds <= 0) throw DomainException(DomainError.INVALID_DURATION)
        val now = time.nowEpochMs()
        val endedAt = if (confirmedSeconds != null) {
            session.startedAtEpochMs?.let { it + seconds * 1000L } ?: now
        } else {
            now
        }
        sessionDao.update(
            session.copy(
                state = SessionState.COMPLETED,
                endedAtEpochMs = endedAt,
                durationSeconds = seconds,
                openTimerKey = null,
                updatedAt = now,
            ),
        )
        StopTimerResult.Completed(sessionId = session.id, durationSeconds = seconds)
    }

    suspend fun cancel() {
        db.withTransaction {
            sessionDao.getOpenTimer()?.let { sessionDao.deleteById(it.id) }
        }
    }

    suspend fun addManual(recordId: String, sessionDate: LocalDate, durationSeconds: Long): String =
        sessionEditor.addManual(recordId, sessionDate, durationSeconds)

    suspend fun update(sessionId: String, sessionDate: LocalDate, durationSeconds: Long) =
        sessionEditor.update(sessionId, sessionDate, durationSeconds)

    suspend fun delete(sessionId: String) = sessionEditor.delete(sessionId)

    suspend fun evaluate(): TimerEvaluation? =
        sessionDao.getOpenTimer()?.let { evaluateSession(it) }

    private fun evaluateSession(session: ReadingSessionEntity): TimerEvaluation =
        TimerRules.evaluate(
            TimerSnapshot(
                startedAtEpochMs = session.startedAtEpochMs ?: session.createdAt,
                startedElapsedRealtimeMs = session.startedElapsedRealtimeMs,
                bootCountAtStart = session.bootCountAtStart,
                nowEpochMs = time.nowEpochMs(),
                nowElapsedRealtimeMs = time.elapsedRealtimeMs(),
                bootCountNow = time.bootCount(),
            ),
        )

    private companion object {
        const val OPEN_TIMER_KEY = "GLOBAL"
    }
}
