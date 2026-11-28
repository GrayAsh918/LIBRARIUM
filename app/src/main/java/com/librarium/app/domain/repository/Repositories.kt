package com.librarium.app.domain.repository

import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.CollectionDraft
import com.librarium.app.domain.model.CollectionDetails
import com.librarium.app.domain.model.Cover
import com.librarium.app.domain.model.LibrarySort
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingRecordWithSessions
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.SeriesDetails
import com.librarium.app.domain.model.SeriesDraft
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkDetails
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkSummary
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface WorkRepository {
    fun observeLibrary(): Flow<List<WorkSummary>>
    fun observeWorkDetails(workId: String): Flow<WorkDetails?>
    fun observeWorkSummariesByIds(workIds: Flow<List<String>>): Flow<List<WorkSummary>>
    suspend fun getWork(workId: String): Work?
    suspend fun getAllWorks(): List<Work>
    suspend fun saveWork(draft: WorkDraft): String
    suspend fun deleteWork(workId: String)
    fun observeAuthors(): Flow<List<com.librarium.app.domain.model.Author>>
    suspend fun getCover(id: String): Cover?
}

interface SeriesRepository {
    fun observeAll(): Flow<List<Series>>
    fun observeDetails(seriesId: String): Flow<SeriesDetails?>
    suspend fun save(draft: SeriesDraft): String
    suspend fun delete(seriesId: String)
    suspend fun addWork(seriesId: String, workId: String, position: Double?, positionLabel: String?)
    suspend fun removeWork(seriesId: String, workId: String)
    suspend fun reorder(seriesId: String, orderedWorkIds: List<String>)
    suspend fun refreshCatalogue(seriesId: String)
    suspend fun importCatalogueItem(seriesId: String, itemId: String): String
    suspend fun addCatalogueWork(seriesId: String, workId: String)
    suspend fun removeCatalogueItem(seriesId: String, itemId: String)
    suspend fun reorderCatalogue(seriesId: String, orderedItemIds: List<String>)
}

interface CollectionRepository {
    fun observeAll(): Flow<List<Collection>>
    fun observeDetails(collectionId: String): Flow<CollectionDetails?>
    suspend fun save(draft: CollectionDraft): String
    suspend fun delete(collectionId: String)
    suspend fun addWork(collectionId: String, workId: String, position: Int? = null)
    suspend fun removeWork(collectionId: String, workId: String)
    suspend fun reorder(collectionId: String, orderedWorkIds: List<String>)
}

sealed interface StopTimerResult {
    data class Completed(val sessionId: String, val durationSeconds: Long) : StopTimerResult
    data class NeedsConfirmation(
        val sessionId: String,
        val candidateSeconds: Long,
        val anomaly: com.librarium.app.domain.reading.TimerAnomaly,
    ) : StopTimerResult
}

interface ReadingRepository {
    fun observeRecordsForWork(workId: String): Flow<List<ReadingRecordWithSessions>>
    fun observeRecord(recordId: String): Flow<ReadingRecordWithSessions?>
    fun observeActiveRecords(): Flow<List<com.librarium.app.domain.model.ActiveReadingItem>>
    fun observeOpenTimer(): Flow<com.librarium.app.domain.model.OpenTimer?>
    fun observeHasOpenTimer(): Flow<Boolean>
    suspend fun getOpenTimer(): com.librarium.app.domain.model.OpenTimer?
    suspend fun getRecord(recordId: String): ReadingRecord?
    suspend fun getRecordWithSessions(recordId: String): ReadingRecordWithSessions?
    suspend fun addToPlanned(workId: String, format: ReadingFormat): String
    suspend fun startReading(workId: String, format: ReadingFormat): String
    suspend fun startNewRecord(workId: String, format: ReadingFormat): String
    suspend fun changeStatus(
        recordId: String,
        status: ReadingStatus,
        localDate: LocalDate,
    )
    suspend fun deleteRecord(recordId: String)
    suspend fun startTimer(recordId: String): String
    suspend fun stopTimer(confirmedSeconds: Long?): StopTimerResult
    suspend fun cancelOpenTimer()
    suspend fun addManualSession(recordId: String, sessionDate: LocalDate, durationSeconds: Long): String
    suspend fun updateSession(sessionId: String, sessionDate: LocalDate, durationSeconds: Long)
    suspend fun deleteSession(sessionId: String)
    suspend fun evaluateOpenTimer(): com.librarium.app.domain.reading.TimerEvaluation?
}

interface StatisticsRepository {
    fun observeStatistics(): Flow<com.librarium.app.domain.statistics.LibraryStatistics>
}

interface BackupRepository {
    suspend fun exportTo(output: java.io.OutputStream): com.librarium.app.domain.backup.BackupSummary
    suspend fun inspect(input: java.io.InputStream): com.librarium.app.domain.backup.BackupPreview
    suspend fun restore(
        input: java.io.InputStream,
        mode: com.librarium.app.domain.backup.ImportMode,
    ): com.librarium.app.domain.backup.ImportSummary
}
