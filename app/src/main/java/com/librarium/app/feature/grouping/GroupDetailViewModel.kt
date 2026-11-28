package com.librarium.app.feature.grouping

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.repository.CollectionRepository
import com.librarium.app.domain.repository.ReadingRepository
import com.librarium.app.domain.repository.SeriesRepository
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class GroupKind { SERIES, COLLECTION }

data class GroupMemberUi(
    val workId: String,
    val title: String,
    val authors: String,
    val positionLabel: String?,
    val completed: Boolean,
    val activeRecordId: String?,
    val activeTimeSeconds: Long,
    val coverPath: String? = null,
    val year: Int? = null,
)

data class GroupCatalogueItemUi(
    val id: String,
    val workId: String?,
    val title: String,
    val originalTitle: String?,
    val authors: String,
    val positionLabel: String?,
    val year: Int?,
    val coverPath: String?,
    val inLibrary: Boolean,
    val readingStatus: ReadingStatus?,
    val readingFormat: ReadingFormat? = null,
    val completed: Boolean,
    val status: SeriesCatalogueStatus,
)

data class GroupDetailUi(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val kind: GroupKind = GroupKind.SERIES,
    val id: String = "",
    val title: String = "",
    val description: String? = null,
    val coverPath: String? = null,
    val completedWorks: Int = 0,
    val totalWorks: Int = 0,
    val inLibraryWorks: Int = 0,
    val activeSeconds: Long = 0,
    val members: List<GroupMemberUi> = emptyList(),
    val catalogueItems: List<GroupCatalogueItemUi> = emptyList(),
    val syncStatus: SeriesSyncStatus = SeriesSyncStatus.NOT_LOADED,
    val lastSyncedAt: Long? = null,
    val hasExternalCatalogue: Boolean = false,
    val availableWorks: List<Pair<String, String>> = emptyList(),
)

@HiltViewModel
class GroupDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val seriesRepository: SeriesRepository,
    private val collectionRepository: CollectionRepository,
    private val readingRepository: ReadingRepository,
    workRepository: WorkRepository,
    coverStorage: CoverStorage,
) : ViewModel() {

    private val seriesId: String? = savedStateHandle.get<String>("seriesId")
    private val collectionId: String? = savedStateHandle.get<String>("collectionId")
    val kind: GroupKind = if (seriesId != null) GroupKind.SERIES else GroupKind.COLLECTION
    val groupId: String = seriesId ?: requireNotNull(collectionId)

    val events = MutableSharedFlow<GroupEvent>(extraBufferCapacity = 4)

    private val detailsFlow = if (seriesId != null) {
        seriesRepository.observeDetails(seriesId).map { details -> details?.toGroupUi(coverStorage) }
    } else {
        collectionRepository.observeDetails(groupId).map { details -> details?.toGroupUi(coverStorage) }
    }

    val uiState: StateFlow<GroupDetailUi> = combine(
        detailsFlow,
        workRepository.observeLibrary(),
    ) { details, library ->
        if (details == null) {
            GroupDetailUi(loading = false, notFound = true, kind = kind, id = groupId)
        } else {
            details.copy(
                loading = false,
                availableWorks = library
                    .filter { summary ->
                        details.members.none { it.workId == summary.work.id } &&
                            details.catalogueItems.none { it.workId == summary.work.id }
                    }
                    .map { it.work.id to it.work.title },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupDetailUi(kind = kind, id = groupId))

    fun addWork(workId: String) = runAction {
        if (kind == GroupKind.SERIES) {
            seriesRepository.addWork(groupId, workId, null, null)
        } else {
            collectionRepository.addWork(groupId, workId)
        }
    }

    fun removeWork(workId: String) = runAction {
        if (kind == GroupKind.SERIES) {
            seriesRepository.removeWork(groupId, workId)
        } else {
            collectionRepository.removeWork(groupId, workId)
        }
    }

    fun move(workId: String, delta: Int) = runAction {
        val ids = uiState.value.members.map { it.workId }.toMutableList()
        val index = ids.indexOf(workId)
        val target = index + delta
        if (index < 0 || target !in ids.indices) return@runAction
        val moved = ids.removeAt(index)
        ids.add(target, moved)
        if (kind == GroupKind.SERIES) {
            seriesRepository.reorder(groupId, ids)
        } else {
            collectionRepository.reorder(groupId, ids)
        }
    }

    fun markCompleted(workId: String) = runAction {
        val member = uiState.value.members.firstOrNull { it.workId == workId } ?: return@runAction
        if (member.completed) return@runAction
        val recordId = member.activeRecordId
            ?: readingRepository.startReading(workId, ReadingFormat.EBOOK)
        readingRepository.changeStatus(recordId, ReadingStatus.COMPLETED, LocalDate.now())
    }

    fun deleteGroup(onDeleted: () -> Unit) = runAction {
        if (kind == GroupKind.SERIES) seriesRepository.delete(groupId) else collectionRepository.delete(groupId)
        onDeleted()
    }

    fun refreshCatalogue() = runAction {
        if (kind == GroupKind.SERIES) seriesRepository.refreshCatalogue(groupId)
    }

    fun addCatalogueItem(itemId: String) {
        if (kind != GroupKind.SERIES) return
        viewModelScope.launch {
            try {
                val workId = seriesRepository.importCatalogueItem(groupId, itemId)
                events.emit(GroupEvent.OpenWork(workId))
            } catch (exception: Exception) {
                events.emit(GroupEvent.ShowError((exception as? DomainException)?.error ?: DomainError.IO_ERROR))
            }
        }
    }

    fun addCatalogueWork(workId: String) = runAction {
        if (kind == GroupKind.SERIES) seriesRepository.addCatalogueWork(groupId, workId)
    }

    fun removeCatalogueItem(itemId: String) = runAction {
        if (kind == GroupKind.SERIES) seriesRepository.removeCatalogueItem(groupId, itemId)
    }

    fun moveCatalogueItem(itemId: String, delta: Int) = runAction {
        val ids = uiState.value.catalogueItems.map { it.id }.toMutableList()
        val index = ids.indexOf(itemId)
        val target = index + delta
        if (index < 0 || target !in ids.indices) return@runAction
        val moved = ids.removeAt(index)
        ids.add(target, moved)
        seriesRepository.reorderCatalogue(groupId, ids)
    }

    private fun runAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (exception: Exception) {
                events.emit(GroupEvent.ShowError((exception as? DomainException)?.error ?: DomainError.IO_ERROR))
            }
        }
    }
}

sealed interface GroupEvent {
    data class ShowError(val error: DomainError) : GroupEvent
    data class OpenWork(val workId: String) : GroupEvent
}
