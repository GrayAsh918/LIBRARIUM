package com.librarium.app.data.repository

import androidx.room.withTransaction
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Manual session entry, editing and deletion for e-book records. */
@Singleton
class ReadingSessionEditor @Inject constructor(
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val time: TimeProvider,
    private val db: com.librarium.app.core.database.LibrariumDatabase,
) {

    suspend fun addManual(recordId: String, sessionDate: LocalDate, durationSeconds: Long): String {
        if (durationSeconds <= 0) throw DomainException(DomainError.INVALID_DURATION)
        return db.withTransaction {
            val record = recordDao.getById(recordId) ?: throw DomainException(DomainError.RECORD_NOT_FOUND)
            if (record.format != ReadingFormat.EBOOK) {
                throw DomainException(DomainError.SESSIONS_ONLY_FOR_EBOOK)
            }
            val now = time.nowEpochMs()
            val id = UUID.randomUUID().toString()
            sessionDao.insert(
                ReadingSessionEntity(
                    id = id,
                    readingRecordId = recordId,
                    entryMode = SessionEntryMode.MANUAL,
                    state = SessionState.COMPLETED,
                    startedAtEpochMs = null,
                    endedAtEpochMs = null,
                    sessionDate = sessionDate.toString(),
                    zoneId = time.currentZone().id,
                    durationSeconds = durationSeconds,
                    startedElapsedRealtimeMs = null,
                    bootCountAtStart = null,
                    openTimerKey = null,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            id
        }
    }

    suspend fun update(sessionId: String, sessionDate: LocalDate, durationSeconds: Long) {
        if (durationSeconds <= 0) throw DomainException(DomainError.INVALID_DURATION)
        db.withTransaction {
            val session = sessionDao.getById(sessionId) ?: throw DomainException(DomainError.TIMER_NOT_FOUND)
            if (session.state != SessionState.COMPLETED) {
                throw DomainException(DomainError.TIMER_REQUIRES_CONFIRMATION)
            }
            sessionDao.update(
                session.copy(
                    sessionDate = sessionDate.toString(),
                    durationSeconds = durationSeconds,
                    updatedAt = time.nowEpochMs(),
                ),
            )
        }
    }

    suspend fun delete(sessionId: String) {
        sessionDao.deleteById(sessionId)
    }
}
