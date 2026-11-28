package com.librarium.app.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.domain.library.LibraryFiltering
import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.LibraryFilterState
import com.librarium.app.domain.model.LibrarySort
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.repository.CollectionRepository
import com.librarium.app.domain.repository.SeriesRepository
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.repository.WorkRepository
import com.librarium.app.domain.statistics.LibraryStatistics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class LibraryTab { WORKS, SERIES, COLLECTIONS }

enum class LibraryViewMode { GRID, LIST }

data class GroupCard(
    val id: String,
    val title: String,
    val coverId: String?,
    val totalWorks: Int,
    val completedWorks: Int,
    val activeSeconds: Long,
    val isSeries: Boolean,
)

data class LibraryUiState(
    val loading: Boolean = true,
    val tab: LibraryTab = LibraryTab.WORKS,
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val query: String = "",
    val status: ReadingStatus? = null,
    val sort: LibrarySort = LibrarySort.DATE_ADDED,
    val works: List<WorkSummary> = emptyList(),
    val groups: List<GroupCard> = emptyList(),
    val totalWorks: Int = 0,
) {
    val hasAnyWorks: Boolean get() = totalWorks > 0
}

private data class LibraryControls(
    val tab: LibraryTab,
    val viewMode: LibraryViewMode,
    val filter: LibraryFilterState,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    workRepository: WorkRepository,
    seriesRepository: SeriesRepository,
    collectionRepository: CollectionRepository,
    statisticsRepository: StatisticsRepository,
) : ViewModel() {

    private val tab = MutableStateFlow(LibraryTab.WORKS)
    private val viewMode = MutableStateFlow(LibraryViewMode.GRID)
    private val query = MutableStateFlow("")
    private val status = MutableStateFlow<ReadingStatus?>(null)
    private val sort = MutableStateFlow(LibrarySort.DATE_ADDED)

    private val controls = combine(tab, viewMode, query, status, sort) { tab, viewMode, query, status, sort ->
        LibraryControls(
            tab = tab,
            viewMode = viewMode,
            filter = LibraryFilterState(query = query, status = status, sort = sort),
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        workRepository.observeLibrary(),
        seriesRepository.observeAll(),
        collectionRepository.observeAll(),
        statisticsRepository.observeStatistics(),
        controls,
    ) { library, series, collections, statistics, controls ->
        val filtered = LibraryFiltering.apply(library, controls.filter)
        LibraryUiState(
            loading = false,
            tab = controls.tab,
            viewMode = controls.viewMode,
            query = controls.filter.query,
            status = controls.filter.status,
            sort = controls.filter.sort,
            works = filtered,
            groups = buildGroups(series, collections, statistics),
            totalWorks = library.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    private fun buildGroups(
        series: List<Series>,
        collections: List<Collection>,
        statistics: LibraryStatistics,
    ): List<GroupCard> {
        val seriesStats = statistics.series.associateBy { it.id }
        val collectionStats = statistics.collections.associateBy { it.id }
        return series.map { item ->
            val stat = seriesStats[item.id]
            GroupCard(
                id = item.id,
                title = item.name,
                coverId = item.coverId,
                totalWorks = stat?.totalWorks ?: 0,
                completedWorks = stat?.completedWorks ?: 0,
                activeSeconds = stat?.activeSeconds ?: 0,
                isSeries = true,
            )
        } + collections.map { item ->
            val stat = collectionStats[item.id]
            GroupCard(
                id = item.id,
                title = item.title,
                coverId = item.coverId,
                totalWorks = stat?.totalWorks ?: 0,
                completedWorks = stat?.completedWorks ?: 0,
                activeSeconds = stat?.activeSeconds ?: 0,
                isSeries = false,
            )
        }
    }

    fun selectTab(value: LibraryTab) { tab.value = value }

    fun toggleViewMode() {
        viewMode.value = if (viewMode.value == LibraryViewMode.GRID) LibraryViewMode.LIST else LibraryViewMode.GRID
    }

    fun updateQuery(value: String) { query.value = value }

    fun updateStatus(value: ReadingStatus?) { status.value = value }

    fun updateSort(value: LibrarySort) { sort.value = value }

    fun clearFilters() {
        query.value = ""
        status.value = null
    }
}
