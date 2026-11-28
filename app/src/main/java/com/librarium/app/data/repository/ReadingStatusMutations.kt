package com.librarium.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.reading.ReadingRules
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Status transitions for reading records, including single-active-record enforcement. */
@Singleton
class ReadingStatusMutations @Inject constructor(
    private val db: LibrariumDatabase,
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val time: TimeProvider,
) {

    suspend fun addToPlanned(workId: String, format: ReadingFormat): String = writeGuarded {
        recordDao.getActiveForWork(workId)?.let { return@writeGuarded it.id }
        val now = time.nowEpochMs()
        val id = UUID.randomUUID().toString()
        recordDao.insert(newRecord(id, workId, format, ReadingStatus.PLANNED, now))
        id
    }

    suspend fun startReading(workId: String, format: ReadingFormat): String = writeGuarded {
        val now = time.nowEpochMs()
        val zone = time.currentZone().id
        val today = time.today().toString()
        val active = recordDao.getActiveForWork(workId)
        if (active != null) {
            if (active.status == ReadingStatus.IN_PROGRESS) return@writeGuarded active.id
            if (!ReadingRules.canTransition(active.status, ReadingStatus.IN_PROGRESS)) {
                throw DomainException(DomainError.INVALID_STATUS_TRANSITION)
            }
            recordDao.update(
                active.copy(
                    status = ReadingStatus.IN_PROGRESS,
                    startedAtEpochMs = active.startedAtEpochMs ?: now,
                    startedLocalDate = active.startedLocalDate ?: today,
                    startedZoneId = active.startedZoneId ?: zone,
                    updatedAt = now,
                ),
            )
            active.id
        } else {
            val id = UUID.randomUUID().toString()
            recordDao.insert(newRecord(id, workId, format, ReadingStatus.IN_PROGRESS, now))
            id
        }
    }

    suspend fun startNewRecord(workId: String, format: ReadingFormat): String = writeGuarded {
        if (recordDao.getActiveForWork(workId) != null) {
            throw DomainException(DomainError.ACTIVE_RECORD_EXISTS)
        }
        val now = time.nowEpochMs()
        val id = UUID.randomUUID().toString()
        recordDao.insert(newRecord(id, workId, format, ReadingStatus.IN_PROGRESS, now))
        id
    }


    suspend fun changeStatus(recordId: String, status: ReadingStatus, localDate: LocalDate) =
        writeGuarded {
            val record = recordDao.getById(recordId) ?: throw DomainException(DomainError.RECORD_NOT_FOUND)
            if (!ReadingRules.canTransition(record.status, status)) {
                throw DomainException(DomainError.INVALID_STATUS_TRANSITION)
            }
            val now = time.nowEpochMs()
            val zone = time.currentZone().id
            val startedDate = ReadingRules.parseLocalDate(record.startedLocalDate)

            if (status == ReadingStatus.COMPLETED) {
                if (sessionDao.getOpenTimerForRecord(recordId) != null) {
                    throw DomainException(DomainError.TIMER_ALREADY_RUNNING)
                }
                if (startedDate != null && localDate.isBefore(startedDate)) {
                    throw DomainException(DomainError.COMPLETION_BEFORE_START)
                }
            }

            val completionInstant = if (localDate == time.today()) {
                now
            } else {
                localDate.atTime(LocalTime.NOON).atZone(ZoneId.of(zone)).toInstant().toEpochMilli()
            }

            val updated = when (status) {
                ReadingStatus.PLANNED -> record.copy(
                    status = status,
                    activeKey = record.workId,
                    updatedAt = now,
                )
                ReadingStatus.IN_PROGRESS -> record.copy(
                    status = status,
                    startedAtEpochMs = record.startedAtEpochMs ?: now,
                    startedLocalDate = record.startedLocalDate ?: localDate.toString(),
                    startedZoneId = record.startedZoneId ?: zone,
                    completedAtEpochMs = null,
                    completedLocalDate = null,
                    completedZoneId = null,
                    activeKey = record.workId,
                    updatedAt = now,
                )
                ReadingStatus.PAUSED -> {
                    if (record.startedLocalDate == null) {
                        throw DomainException(DomainError.INVALID_STATUS_TRANSITION)
                    }
                    record.copy(status = status, activeKey = record.workId, updatedAt = now)
                }
                ReadingStatus.COMPLETED -> record.copy(
                    status = status,
                    startedAtEpochMs = record.startedAtEpochMs ?: completionInstant,
                    startedLocalDate = record.startedLocalDate ?: localDate.toString(),
                    startedZoneId = record.startedZoneId ?: zone,
                    completedAtEpochMs = completionInstant,
                    completedLocalDate = localDate.toString(),
                    completedZoneId = zone,
                    activeKey = null,
                    updatedAt = now,
                )
                ReadingStatus.ABANDONED -> record.copy(
                    status = status,
                    activeKey = null,
                    completedAtEpochMs = null,
                    completedLocalDate = null,
                    completedZoneId = null,
                    updatedAt = now,
                )
            }
            recordDao.update(updated)
        }

    suspend fun deleteRecord(recordId: String) {
        db.withTransaction {
            recordDao.getById(recordId) ?: throw DomainException(DomainError.RECORD_NOT_FOUND)
            if (sessionDao.getOpenTimerForRecord(recordId) != null) {
                throw DomainException(DomainError.TIMER_ALREADY_RUNNING)
            }
            recordDao.deleteById(recordId)
        }
    }

    private fun newRecord(
        id: String,
        workId: String,
        format: ReadingFormat,
        status: ReadingStatus,
        now: Long,
    ): ReadingRecordEntity {
        val started = status != ReadingStatus.PLANNED
        return ReadingRecordEntity(
            id = id,
            workId = workId,
            editionId = null,
            format = format,
            status = status,
            startedAtEpochMs = if (started) now else null,
            completedAtEpochMs = null,
            startedLocalDate = if (started) time.today().toString() else null,
            startedZoneId = if (started) time.currentZone().id else null,
            completedLocalDate = null,
            completedZoneId = null,
            activeKey = workId,
            createdAt = now,
            updatedAt = now,
        )
    }

    private suspend fun <T> writeGuarded(block: suspend () -> T): T =
        try {
            db.withTransaction { block() }
        } catch (exception: SQLiteConstraintException) {
            throw DomainException(DomainError.ACTIVE_RECORD_EXISTS, cause = exception)
        }
}
