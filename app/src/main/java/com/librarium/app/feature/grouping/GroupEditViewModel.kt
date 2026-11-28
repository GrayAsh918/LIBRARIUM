package com.librarium.app.feature.grouping

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.domain.model.CollectionDraft
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.SeriesDraft
import com.librarium.app.domain.repository.CollectionRepository
import com.librarium.app.domain.repository.SeriesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val title: String = "",
    val description: String = "",
    val editor: String = "",
    val publisher: String = "",
    val year: String = "",
    val isbn: String = "",
    val existingCoverPath: String? = null,
    val newCover: CoverDraft? = null,
    val saving: Boolean = false,
)

@HiltViewModel
class GroupEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val seriesRepository: SeriesRepository,
    private val collectionRepository: CollectionRepository,
    private val coverStorage: CoverStorage,
) : ViewModel() {

    private val seriesRoute: Boolean = savedStateHandle.contains("seriesId")
    private val seriesId: String? = savedStateHandle.get<String>("seriesId")?.takeIf { it.isNotBlank() }
    private val collectionId: String? = savedStateHandle.get<String>("collectionId")?.takeIf { it.isNotBlank() }
    val kind: GroupKind = if (seriesRoute) GroupKind.SERIES else GroupKind.COLLECTION
    private val groupId: String? = seriesId ?: collectionId

    private val _uiState = MutableStateFlow(GroupEditUiState(isNew = groupId == null, loading = groupId != null))
    val uiState: StateFlow<GroupEditUiState> = _uiState.asStateFlow()
    val events = MutableSharedFlow<GroupEditEvent>(extraBufferCapacity = 4)

    init {
        val id = groupId
        if (id != null) {
            viewModelScope.launch { load(id) }
        } else {
            _uiState.value = _uiState.value.copy(loading = false)
        }
    }

    private suspend fun load(id: String) {
        if (seriesId != null) {
            val details = seriesRepository.observeDetails(seriesId).first()
            if (details == null) {
                fail()
                return
            }
            _uiState.value = GroupEditUiState(
                loading = false,
                isNew = false,
                title = details.series.name,
                description = details.series.description.orEmpty(),
                existingCoverPath = details.cover?.let { coverPath(it) },
            )
        } else {
            val details = collectionRepository.observeDetails(id).first()
            if (details == null) {
                fail()
                return
            }
            _uiState.value = GroupEditUiState(
                loading = false,
                isNew = false,
                title = details.collection.title,
                description = details.collection.description.orEmpty(),
                editor = details.collection.editorOrAuthor.orEmpty(),
                publisher = details.collection.publisher.orEmpty(),
                year = details.collection.publicationYear?.toString().orEmpty(),
                isbn = details.collection.isbn.orEmpty(),
                existingCoverPath = details.cover?.let { coverPath(it) },
            )
        }
    }

    private suspend fun fail() {
        events.emit(GroupEditEvent.ShowError(DomainError.GROUP_NOT_FOUND))
        _uiState.value = _uiState.value.copy(loading = false)
    }

    private fun coverPath(cover: com.librarium.app.domain.model.Cover): String? =
        coverStorage.absolutePath(cover.thumbnailRelativePath ?: cover.relativePath)

    fun setTitle(value: String) = update { copy(title = value) }
    fun setDescription(value: String) = update { copy(description = value) }
    fun setEditor(value: String) = update { copy(editor = value) }
    fun setPublisher(value: String) = update { copy(publisher = value) }
    fun setYear(value: String) = update { copy(year = value.filter { it.isDigit() }.take(4)) }
    fun setIsbn(value: String) = update { copy(isbn = value) }

    fun importCover(uri: Uri) {
        viewModelScope.launch {
            try {
                val draft = coverStorage.importFromUri(uri)
                update { copy(newCover = draft) }
            } catch (exception: Exception) {
                events.emit(GroupEditEvent.ShowError(DomainError.IO_ERROR))
            }
        }
    }


    fun save() {
        val state = _uiState.value
        if (state.saving) return
        viewModelScope.launch {
            update { copy(saving = true) }
            try {
                if (kind == GroupKind.SERIES) {
                    seriesRepository.save(
                        SeriesDraft(
                            id = seriesId,
                            name = state.title,
                            description = state.description,
                            coverDraft = state.newCover,
                        ),
                    )
                } else {
                    collectionRepository.save(
                        CollectionDraft(
                            id = collectionId,
                            title = state.title,
                            description = state.description,
                            editorOrAuthor = state.editor,
                            publisher = state.publisher,
                            publicationYear = state.year.toIntOrNull(),
                            isbn = state.isbn,
                            coverDraft = state.newCover,
                        ),
                    )
                }
                events.emit(GroupEditEvent.Saved)
            } catch (exception: Exception) {
                events.emit(GroupEditEvent.ShowError((exception as? DomainException)?.error ?: DomainError.IO_ERROR))
            } finally {
                update { copy(saving = false) }
            }
        }
    }

    private fun update(block: GroupEditUiState.() -> GroupEditUiState) {
        _uiState.value = _uiState.value.block()
    }
}

sealed interface GroupEditEvent {
    data object Saved : GroupEditEvent
    data class ShowError(val error: DomainError) : GroupEditEvent
}
