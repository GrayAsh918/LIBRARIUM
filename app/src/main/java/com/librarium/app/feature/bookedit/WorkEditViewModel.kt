package com.librarium.app.feature.bookedit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.common.parseMinutesToSeconds
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WorkEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val title: String = "",
    val subtitle: String = "",
    val authors: String = "",
    val description: String = "",
    val year: String = "",
    val language: String = "",
    val pages: String = "",
    val workType: WorkType = WorkType.NOVEL,
    val existingCoverPath: String? = null,
    val newCover: CoverDraft? = null,
    val saving: Boolean = false,
)

@HiltViewModel
class WorkEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: WorkRepository,
    private val coverStorage: CoverStorage,
) : ViewModel() {

    private val workId: String? = savedStateHandle.get<String>("workId")?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(WorkEditUiState(isNew = workId == null, loading = workId != null))
    val uiState: StateFlow<WorkEditUiState> = _uiState.asStateFlow()

    val events = MutableSharedFlow<WorkEditEvent>(extraBufferCapacity = 4)

    init {
        val id = workId
        if (id != null) {
            viewModelScope.launch {
                val details = repository.observeWorkDetails(id).first()
                if (details == null) {
                    events.emit(WorkEditEvent.ShowError(DomainError.WORK_NOT_FOUND))
                    _uiState.value = _uiState.value.copy(loading = false)
                    return@launch
                }
                _uiState.value = WorkEditUiState(
                    loading = false,
                    isNew = false,
                    title = details.work.title,
                    subtitle = details.work.subtitle.orEmpty(),
                    authors = details.authors.joinToString(", ") { it.displayName },
                    description = details.work.description.orEmpty(),
                    year = details.work.publicationYear?.toString().orEmpty(),
                    language = details.work.languageCode.orEmpty(),
                    pages = details.work.pageCount?.toString().orEmpty(),
                    workType = details.work.workType,
                    existingCoverPath = details.cover?.let { repositoryCoverPath(it) },
                )
            }
        } else {
            _uiState.value = _uiState.value.copy(loading = false)
        }
    }

    private fun repositoryCoverPath(cover: com.librarium.app.domain.model.Cover): String? =
        coverStorage.absolutePath(cover.thumbnailRelativePath ?: cover.relativePath)

    fun setTitle(value: String) = update { copy(title = value) }
    fun setSubtitle(value: String) = update { copy(subtitle = value) }
    fun setAuthors(value: String) = update { copy(authors = value) }
    fun setDescription(value: String) = update { copy(description = value) }
    fun setYear(value: String) = update { copy(year = value.filter { it.isDigit() }.take(4)) }
    fun setLanguage(value: String) = update { copy(language = value) }
    fun setPages(value: String) = update { copy(pages = value.filter { it.isDigit() }.take(6)) }
    fun setWorkType(value: WorkType) = update { copy(workType = value) }

    fun importCover(uri: Uri) {
        viewModelScope.launch {
            try {
                val draft = coverStorage.importFromUri(uri)
                update { copy(newCover = draft) }
            } catch (exception: Exception) {
                events.emit(WorkEditEvent.ShowError(DomainError.IO_ERROR))
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.saving) return
        val draft = WorkDraft(
            id = workId,
            title = state.title,
            subtitle = state.subtitle,
            authors = state.authors.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            description = state.description,
            publicationYear = state.year.toIntOrNull(),
            languageCode = state.language,
            workType = state.workType,
            pageCount = state.pages.toIntOrNull(),
            coverDraft = state.newCover,
        )
        viewModelScope.launch {
            update { copy(saving = true) }
            try {
                repository.saveWork(draft)
                events.emit(WorkEditEvent.Saved)
            } catch (exception: Exception) {
                val error = (exception as? DomainException)?.error ?: DomainError.IO_ERROR
                events.emit(WorkEditEvent.ShowError(error))
            } finally {
                update { copy(saving = false) }
            }
        }
    }

    private fun update(block: WorkEditUiState.() -> WorkEditUiState) {
        _uiState.value = _uiState.value.block()
    }
}

sealed interface WorkEditEvent {
    data object Saved : WorkEditEvent
    data class ShowError(val error: DomainError) : WorkEditEvent
}

@Suppress("unused")
private fun keepImports(text: String): Long? = parseMinutesToSeconds(text)
