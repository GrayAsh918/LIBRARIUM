package com.librarium.app.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.repository.CatalogueRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CatalogueUiState(
    val query: String = "",
    val loading: Boolean = false,
    val searched: Boolean = false,
    val results: List<CatalogueBook> = emptyList(),
    val failedProviders: List<ExternalProvider> = emptyList(),
    val importingKey: String? = null,
    val error: DomainError? = null,
)

@HiltViewModel
class CatalogueViewModel @Inject constructor(
    private val repository: CatalogueRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatalogueUiState())
    val uiState: StateFlow<CatalogueUiState> = _uiState.asStateFlow()

    fun updateQuery(value: String) {
        _uiState.value = _uiState.value.copy(query = value)
    }

    fun search() {
        val query = _uiState.value.query.trim()
        if (query.isEmpty() || _uiState.value.loading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null, searched = true)
            try {
                val result = repository.search(query)
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    results = result.books,
                    failedProviders = result.failedProviders,
                )
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = (exception as? DomainException)?.error ?: DomainError.IO_ERROR,
                )
            }
        }
    }

    fun importBook(book: CatalogueBook, onImported: (String) -> Unit) {
        val key = book.provider.name + ":" + book.externalId
        if (_uiState.value.importingKey != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importingKey = key, error = null)
            try {
                val workId = repository.importBook(book)
                _uiState.value = _uiState.value.copy(importingKey = null)
                onImported(workId)
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    importingKey = null,
                    error = (exception as? DomainException)?.error ?: DomainError.IO_ERROR,
                )
            }
        }
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
