package com.librarium.app.feature.reading

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.common.parseMinutesToSeconds
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingRecordWithSessions
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.WorkDetails
import com.librarium.app.domain.reading.TimerRules
import com.librarium.app.domain.reading.TimerSnapshot
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.StopTimerResult
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ReadingUiState(
    val loading: Boolean = true,
    val record: ReadingRecordWithSessions? = null,
    val work: WorkDetails? = null,
    val hasOpenTimer: Boolean = false,
    val elapsedSeconds: Long = 0,
    val timerNeedsConfirmation: Boolean = false,
)

sealed interface ReadingEvent {
    data class ShowError(val error: DomainError) : ReadingEvent
    data class TimerStopped(val seconds: Long) : ReadingEvent
    data class ConfirmTimer(val candidateSeconds: Long) : ReadingEvent
}

@HiltViewModel
class ReadingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReadingRepository,
    private val workRepository: WorkRepository,
    private val time: TimeProvider,
) : ViewModel() {

    val recordId: String = checkNotNull(savedStateHandle["recordId"])

    private val elapsed = MutableStateFlow(0L)
    private val anomaly = MutableStateFlow(false)
    val events = MutableSharedFlow<ReadingEvent>(extraBufferCapacity = 4)

    val uiState: StateFlow<ReadingUiState> = combine(
        repository.observeRecord(recordId),
        repository.observeOpenTimer(),
        elapsed,
        anomaly,
        repository.observeRecord(recordId)
            .map { it?.record?.workId }
            .distinctUntilChanged()
            .flatMapLatest { workId ->
                if (workId == null) flowOf(null) else workRepository.observeWorkDetails(workId)
            },
    ) { record, timer, seconds, needsConfirmation, work ->
        ReadingUiState(
            loading = false,
            record = record,
            work = work,
            hasOpenTimer = timer?.record?.id == recordId,
            elapsedSeconds = seconds,
            timerNeedsConfirmation = needsConfirmation,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadingUiState())

    /** Recomputes the open timer duration once per second without writing to the database. */
    fun tick() {
        viewModelScope.launch {
            val timer = repository.getOpenTimer()
            if (timer == null || timer.record.id != recordId) {
                elapsed.value = 0
                anomaly.value = false
                return@launch
            }
            val evaluation = TimerRules.evaluate(
                TimerSnapshot(
                    startedAtEpochMs = timer.session.startedAtEpochMs ?: timer.session.createdAt,
                    startedElapsedRealtimeMs = timer.session.startedElapsedRealtimeMs,
                    bootCountAtStart = timer.session.bootCountAtStart,
                    nowEpochMs = time.nowEpochMs(),
                    nowElapsedRealtimeMs = time.elapsedRealtimeMs(),
                    bootCountNow = time.bootCount(),
                ),
            )
            elapsed.value = evaluation.elapsedSeconds
            anomaly.value = evaluation.requiresConfirmation
        }
    }

    fun startTimer() = runAction { repository.startTimer(recordId) }

    fun stopTimer() {
        viewModelScope.launch {
            try {
                when (val result = repository.stopTimer(null)) {
                    is StopTimerResult.Completed -> events.emit(ReadingEvent.TimerStopped(result.durationSeconds))
                    is StopTimerResult.NeedsConfirmation ->
                        events.emit(ReadingEvent.ConfirmTimer(result.candidateSeconds))
                }
            } catch (exception: Exception) {
                events.emit(ReadingEvent.ShowError(mapError(exception)))
            }
        }
    }

    fun confirmTimer(minutesText: String) {
        val seconds = parseMinutesToSeconds(minutesText)
        if (seconds == null) {
            viewModelScope.launch { events.emit(ReadingEvent.ShowError(DomainError.INVALID_DURATION)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.stopTimer(seconds)
                events.emit(ReadingEvent.TimerStopped(seconds))
            } catch (exception: Exception) {
                events.emit(ReadingEvent.ShowError(mapError(exception)))
            }
        }
    }

    fun discardTimer() = runAction { repository.cancelOpenTimer() }


    fun changeStatus(status: ReadingStatus, date: LocalDate) = runAction {
        repository.changeStatus(recordId, status, date)
    }

    fun addManualSession(date: LocalDate, minutesText: String) {
        val seconds = parseMinutesToSeconds(minutesText)
        if (seconds == null) {
            viewModelScope.launch { events.emit(ReadingEvent.ShowError(DomainError.INVALID_DURATION)) }
            return
        }
        runAction { repository.addManualSession(recordId, date, seconds) }
    }

    fun updateSession(sessionId: String, date: LocalDate, minutesText: String) {
        val seconds = parseMinutesToSeconds(minutesText)
        if (seconds == null) {
            viewModelScope.launch { events.emit(ReadingEvent.ShowError(DomainError.INVALID_DURATION)) }
            return
        }
        runAction { repository.updateSession(sessionId, date, seconds) }
    }

    fun deleteSession(sessionId: String) = runAction { repository.deleteSession(sessionId) }

    fun deleteRecord(onDeleted: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteRecord(recordId)
                onDeleted()
            } catch (exception: Exception) {
                events.emit(ReadingEvent.ShowError(mapError(exception)))
            }
        }
    }

    private fun runAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (exception: Exception) {
                events.emit(ReadingEvent.ShowError(mapError(exception)))
            }
        }
    }

    private fun mapError(exception: Exception): DomainError =
        (exception as? DomainException)?.error ?: DomainError.IO_ERROR
}
