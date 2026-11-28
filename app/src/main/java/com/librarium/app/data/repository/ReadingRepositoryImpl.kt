package com.librarium.app.data.repository

import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.ReadingSessionDao
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.ActiveReadingItem
import com.librarium.app.domain.model.OpenTimer
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingRecordWithSessions
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.reading.TimerEvaluation
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.StopTimerResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadingRepositoryImpl @Inject constructor(
    private val recordDao: ReadingRecordDao,
    private val sessionDao: ReadingSessionDao,
    private val coverDao: CoverDao,
    private val dataStore: LibraryDataStore,
    private val openTimerBuilder: OpenTimerBuilder,
    private val statusMutations: ReadingStatusMutations,
    private val timerController: ReadingTimerController,
) : ReadingRepository {

    override fun observeRecordsForWork(workId: String): Flow<List<ReadingRecordWithSessions>> =
        combine(recordDao.observeForWork(workId), sessionDao.observeAll()) { records, sessions ->
            records.map { record ->
                ReadingRecordWithSessions(
                    record = record.toDomain(),
                    sessions = sessions
                        .filter { it.readingRecordId == record.id }
                        .sortedByDescending { it.sessionDate }
                        .map { it.toDomain() },
                )
            }
        }

    override fun observeRecord(recordId: String): Flow<ReadingRecordWithSessions?> =
        combine(recordDao.observeById(recordId), sessionDao.observeAll()) { record, sessions ->
            record?.let {
                ReadingRecordWithSessions(
                    record = it.toDomain(),
                    sessions = sessions
                        .filter { session -> session.readingRecordId == recordId }
                        .sortedByDescending { session -> session.sessionDate }
                        .map { session -> session.toDomain() },
                )
            }
        }

    override fun observeActiveRecords(): Flow<List<ActiveReadingItem>> =
        combine(dataStore.core, dataStore.reading, coverDao.observeAll()) { core, reading, covers ->
            ActiveReadingBuilder.build(core, reading, covers)
        }

    override fun observeOpenTimer(): Flow<OpenTimer?> =
        sessionDao.observeOpenTimer().mapLatest { session ->
            session?.let { openTimerBuilder.build(it) }
        }

    override fun observeHasOpenTimer(): Flow<Boolean> =
        sessionDao.observeOpenTimer().map { it != null }

    override suspend fun getOpenTimer(): OpenTimer? =
        sessionDao.getOpenTimer()?.let { openTimerBuilder.build(it) }

    override suspend fun getRecord(recordId: String): ReadingRecord? =
        recordDao.getById(recordId)?.toDomain()

    override suspend fun getRecordWithSessions(recordId: String): ReadingRecordWithSessions? {
        val record = recordDao.getById(recordId) ?: return null
        return ReadingRecordWithSessions(
            record = record.toDomain(),
            sessions = sessionDao.getForRecord(recordId)
                .sortedByDescending { it.sessionDate }
                .map { it.toDomain() },
        )
    }

    override suspend fun addToPlanned(workId: String, format: ReadingFormat): String =
        statusMutations.addToPlanned(workId, format)

    override suspend fun startReading(workId: String, format: ReadingFormat): String =
        statusMutations.startReading(workId, format)

    override suspend fun startNewRecord(workId: String, format: ReadingFormat): String =
        statusMutations.startNewRecord(workId, format)

    override suspend fun changeStatus(recordId: String, status: ReadingStatus, localDate: LocalDate) =
        statusMutations.changeStatus(recordId, status, localDate)

    override suspend fun deleteRecord(recordId: String) = statusMutations.deleteRecord(recordId)

    override suspend fun startTimer(recordId: String): String = timerController.start(recordId)

    override suspend fun stopTimer(confirmedSeconds: Long?): StopTimerResult =
        timerController.stop(confirmedSeconds)

    override suspend fun cancelOpenTimer() = timerController.cancel()

    override suspend fun addManualSession(recordId: String, sessionDate: LocalDate, durationSeconds: Long): String =
        timerController.addManual(recordId, sessionDate, durationSeconds)

    override suspend fun updateSession(sessionId: String, sessionDate: LocalDate, durationSeconds: Long) =
        timerController.update(sessionId, sessionDate, durationSeconds)

    override suspend fun deleteSession(sessionId: String) = timerController.delete(sessionId)

    override suspend fun evaluateOpenTimer(): TimerEvaluation? = timerController.evaluate()
}
