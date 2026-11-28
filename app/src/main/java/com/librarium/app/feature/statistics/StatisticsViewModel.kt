package com.librarium.app.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.statistics.LibraryStatistics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    statisticsRepository: StatisticsRepository,
) : ViewModel() {
    val statistics: StateFlow<LibraryStatistics> = statisticsRepository.observeStatistics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryStatistics())
}
