package com.librarium.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.time.TimeProvider
import com.librarium.app.domain.model.ActiveReadingItem
import com.librarium.app.domain.model.OpenTimer
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

enum class Greeting { MORNING, DAY, EVENING }

data class HomeUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val greeting: Greeting = Greeting.DAY,
    val reading: List<ActiveReadingItem> = emptyList(),
    val listening: List<ActiveReadingItem> = emptyList(),
    val openTimer: OpenTimer? = null,
    val completedThisMonth: Int = 0,
    val activeSecondsThisMonth: Long = 0,
    val recentCompleted: List<WorkSummary> = emptyList(),
    val totalWorks: Int = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    workRepository: WorkRepository,
    readingRepository: ReadingRepository,
    statisticsRepository: StatisticsRepository,
    private val time: TimeProvider,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        readingRepository.observeActiveRecords(),
        readingRepository.observeOpenTimer(),
        statisticsRepository.observeStatistics(),
        workRepository.observeLibrary(),
    ) { active, openTimer, statistics, library ->
        val month = statistics.monthlyActiveSeconds.lastOrNull()?.value ?: 0L
        HomeUiState(
            loading = false,
            today = time.today(),
            greeting = when (time.nowInstant().atZone(time.currentZone()).hour) {
                in 5..11 -> Greeting.MORNING
                in 12..17 -> Greeting.DAY
                else -> Greeting.EVENING
            },
            reading = active.filter { it.record.format == ReadingFormat.EBOOK },
            listening = active.filter { it.record.format == ReadingFormat.AUDIO },
            openTimer = openTimer,
            completedThisMonth = statistics.completedThisMonth,
            activeSecondsThisMonth = month,
            recentCompleted = library
                .filter { it.latestStatus == ReadingStatus.COMPLETED }
                .sortedByDescending { it.lastActivityAt }
                .take(4),
            totalWorks = library.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
