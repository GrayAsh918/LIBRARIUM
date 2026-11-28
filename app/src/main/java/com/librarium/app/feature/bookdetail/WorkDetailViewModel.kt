package com.librarium.app.feature.bookdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.OpenTimer
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.WorkDetails
import com.librarium.app.domain.repository.CollectionRepository
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.SeriesRepository
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class WorkDetailUiState(
    val loading: Boolean = true,
    val details: WorkDetails? = null,
    val openTimer: OpenTimer? = null,
    val collections: List<Collection> = emptyList(),
    val series: List<Series> = emptyList(),
    val selectedFormat: ReadingFormat = ReadingFormat.EBOOK,
)

sealed interface WorkDetailEvent {
    data class OpenReading(val recordId: String) : WorkDetailEvent
    data class ShowError(val error: DomainError) : WorkDetailEvent
    data object WorkDeleted : WorkDetailEvent
}

@HiltViewModel
class WorkDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workRepository: WorkRepository,
    private val readingRepository: ReadingRepository,
    private val collectionRepository: CollectionRepository,
    private val seriesRepository: SeriesRepository,
) : ViewModel() {

    val workId: String = checkNotNull(savedStateHandle["workId"])

    private val selectedFormat = MutableStateFlow(ReadingFormat.EBOOK)
    val events = MutableSharedFlow<WorkDetailEvent>(extraBufferCapacity = 4)

    val uiState: StateFlow<WorkDetailUiState> = combine(
        workRepository.observeWorkDetails(workId),
        readingRepository.observeOpenTimer(),
        collectionRepository.observeAll(),
        seriesRepository.observeAll(),
        selectedFormat,
    ) { details, timer, collections, series, format ->
        WorkDetailUiState(
            loading = false,
            details = details,
            openTimer = timer?.takeIf { it.record.workId == workId },
            collections = collections,
            series = series,
            selectedFormat = format,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkDetailUiState())

    fun selectFormat(format: ReadingFormat) { selectedFormat.value = format }

    fun startReading() {
        launchAction {
            val recordId = readingRepository.startReading(workId, selectedFormat.value)
            events.emit(WorkDetailEvent.OpenReading(recordId))
        }
    }

    fun addToPlanned() {
        launchAction { readingRepository.addToPlanned(workId, selectedFormat.value) }
    }

    fun changeStatus(recordId: String, status: ReadingStatus, date: LocalDate) {
        launchAction { readingRepository.changeStatus(recordId, status, date) }
    }

    fun deleteRecord(recordId: String) {
        launchAction { readingRepository.deleteRecord(recordId) }
    }

    fun deleteWork() {
        launchAction {
            workRepository.deleteWork(workId)
            events.emit(WorkDetailEvent.WorkDeleted)
        }
    }

    fun addToCollection(collectionId: String) {
        launchAction { collectionRepository.addWork(collectionId, workId) }
    }

    fun addToSeries(seriesId: String, positionLabel: String?) {
        launchAction { seriesRepository.addWork(seriesId, workId, null, positionLabel) }
    }

    fun startTimer(recordId: String) {
        launchAction { readingRepository.startTimer(recordId) }
    }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (exception: Exception) {
                events.emit(WorkDetailEvent.ShowError(mapError(exception)))
            }
        }
    }

    private fun mapError(exception: Exception): DomainError =
        (exception as? DomainException)?.error ?: DomainError.IO_ERROR
}
