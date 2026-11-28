package com.librarium.app.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.catalogue.ProviderSearchState
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.repository.CatalogueRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CatalogueUiState(
    val query: String = "",
    val searched: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val results: List<CatalogueBook> = emptyList(),
    val providers: List<ProviderSearchState> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = false,
    val fromCache: Boolean = false,
    val offline: Boolean = false,
    val allProvidersUnavailable: Boolean = false,
    val importingKey: String? = null,
    val error: DomainError? = null,
)

@HiltViewModel
class CatalogueViewModel @Inject constructor(
    private val repository: CatalogueRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatalogueUiState())
    val uiState: StateFlow<CatalogueUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var debounceJob: Job? = null

    fun updateQuery(value: String) {
        val previous = _uiState.value.query
        debounceJob?.cancel()
        if (value != previous) {
            searchJob?.cancel()
        }
        _uiState.update {
            if (value == previous) {
                it.copy(query = value)
            } else {
                it.copy(
                    query = value,
                    searched = false,
                    loading = false,
                    loadingMore = false,
                    results = emptyList(),
                    providers = emptyList(),
                    hasMore = false,
                    fromCache = false,
                    offline = false,
                    allProvidersUnavailable = false,
                )
            }
        }
        if (value.trim().length < 2) return
        debounceJob = viewModelScope.launch {
            delay(DEBOUNCE_MILLIS)
            performSearch(value, page = 0, append = false)
        }
    }

    fun submitSearch() {
        debounceJob?.cancel()
        val query = _uiState.value.query
        if (query.isBlank()) return
        performSearch(query, page = 0, append = false)
    }

    fun clearQuery() {
        debounceJob?.cancel()
        searchJob?.cancel()
        _uiState.value = CatalogueUiState()
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.loading || state.loadingMore || state.importingKey != null) return
        performSearch(state.query, page = state.page + 1, append = true)
    }

    fun importBook(book: CatalogueBook, onImported: (String) -> Unit) {
        if (_uiState.value.importingKey != null) return
        val key = book.stableKey
        viewModelScope.launch {
            _uiState.update { it.copy(importingKey = key, error = null) }
            try {
                val workId = repository.importBook(book)
                _uiState.update { it.copy(importingKey = null) }
                onImported(workId)
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        importingKey = null,
                        error = (exception as? DomainException)?.error ?: DomainError.IO_ERROR,
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun performSearch(query: String, page: Int, append: Boolean) {
        val requestQuery = query.trim()
        if (requestQuery.isEmpty()) return
        debounceJob?.cancel()
        searchJob?.cancel()
        _uiState.update { current ->
            current.copy(
                loading = !append,
                loadingMore = append,
                searched = true,
                error = null,
                results = if (append) current.results else emptyList(),
                providers = if (append) current.providers else emptyList(),
                hasMore = if (append) current.hasMore else false,
                fromCache = false,
                offline = false,
                allProvidersUnavailable = false,
            )
        }
        searchJob = viewModelScope.launch {
            try {
                repository.search(requestQuery, page).collect { snapshot ->
                    if (!isCurrent(snapshot, requestQuery)) return@collect
                    applySnapshot(snapshot, append)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        error = (exception as? DomainException)?.error ?: DomainError.IO_ERROR,
                    )
                }
            }
        }
    }

    private fun isCurrent(snapshot: CatalogueSearchSnapshot, requestQuery: String): Boolean =
        normalizeForMatch(snapshot.query) == normalizeForMatch(requestQuery) &&
            normalizeForMatch(_uiState.value.query) == normalizeForMatch(requestQuery)

    private fun applySnapshot(snapshot: CatalogueSearchSnapshot, append: Boolean) {
        _uiState.update { current ->
            val merged = if (append) mergeResults(current.results, snapshot.books) else snapshot.books
            current.copy(
                loading = !snapshot.isComplete && !append,
                loadingMore = append && !snapshot.isComplete,
                results = merged,
                providers = snapshot.providers,
                page = snapshot.page,
                hasMore = snapshot.hasMore,
                fromCache = snapshot.fromCache,
                offline = snapshot.offline,
                allProvidersUnavailable = snapshot.allProvidersUnavailable && merged.isEmpty(),
            )
        }
    }

    private fun mergeResults(
        existing: List<CatalogueBook>,
        next: List<CatalogueBook>,
    ): List<CatalogueBook> {
        val result = existing.toMutableList()
        val keys = existing.map { it.stableKey }.toMutableSet()
        next.forEach { book ->
            if (keys.add(book.stableKey)) result += book
        }
        return result
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 500L
    }
}
